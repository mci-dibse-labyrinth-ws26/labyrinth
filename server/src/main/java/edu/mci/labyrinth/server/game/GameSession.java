package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.InvalidPushException;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.PositionOccupiedException;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.RuleValidator;
import edu.mci.labyrinth.core.TargetUnreachableException;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.command.UseBonusMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.TimeoutWarningMessage;
import edu.mci.labyrinth.protocol.message.event.TreasureFoundMessage;
import edu.mci.labyrinth.protocol.model.CurrentTurnInfo;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.GameOverReason;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.GameStats;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.RankingEntry;
import edu.mci.labyrinth.protocol.model.ScoreBreakdown;
import edu.mci.labyrinth.protocol.model.TurnState;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.LobbyMember;
import edu.mci.labyrinth.server.net.TaskScheduler;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Authoritative game state and turn loop without bonuses (AE-3, F-210 to F-216).
 * All commands and timer callbacks are serialized by a single worker. The output
 * adapter must not call back into the session or acquire locks held by its callers.
 */
public final class GameSession implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(GameSession.class);
    private static final Duration TURN_LIMIT = Duration.ofSeconds(GameStartSettings.TURN_TIMEOUT_IN_SECONDS);
    private static final Duration WARNING_LIMIT = Duration.ofSeconds(3);
    private final ExecutorService queue = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "labyrinth-game-session");
        thread.setDaemon(true);
        return thread;
    });
    private final InstantSource clock;
    private final TaskScheduler scheduler;
    private final BiConsumer<String, Message> output;
    private final int durationSeconds;
    private final Map<PlayerColor, PlayerState> players = new EnumMap<>(PlayerColor.class);
    private final Map<String, PlayerState> byId = new HashMap<>();
    private final List<PlayerColor> order;
    private Map<PlayerColor, Position> positions;
    private Board board;
    private edu.mci.labyrinth.core.Push previousPush;
    private Push lastPush;
    private TurnState phase = TurnState.WAITING_FOR_PUSH;
    private int turnIndex;
    private Instant turnDeadline;
    private Instant gameDeadline;
    private TaskScheduler.ScheduledTask turnTimer;
    private long turnGeneration;
    private boolean started;
    private boolean finished;

    /**
     * Creates a session from the generated game setup.
     * @param setup initial game board, player positions and private treasure decks
     * @param members lobby participants
     * @param settings validated game configuration
     * @param clock injected time source (AE-6)
     * @param scheduler injected timer scheduler (AE-6)
     * @param output event sink; null recipient means broadcast, otherwise private delivery
     */
    public GameSession(GameSetup setup, List<LobbyMember> members, GameStartSettings settings,
                       InstantSource clock, TaskScheduler scheduler, BiConsumer<String, Message> output) {
        this.clock = Objects.requireNonNull(clock);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.output = Objects.requireNonNull(output);
        durationSeconds = settings.gameDurationInSeconds();
        board = setup.board();
        positions = new EnumMap<>(setup.startPositions());
        order = setup.turnOrder();
        for (LobbyMember member : members) {
            PlayerState player = new PlayerState(member, setup.startPositions().get(member.color()),
                setup.treasureDecks().get(member.color()));
            players.put(member.color(), player);
            byId.put(member.playerId(), player);
        }
        if (!players.keySet().equals(setup.startPositions().keySet()) || byId.size() != players.size()) {
            throw new IllegalArgumentException("Lobby members do not match game setup");
        }
    }

    /** Starts the game and sends the initial public and private messages (F-210). */
    public void start() {
        run(() -> {
            if (started || finished) {
                throw new IllegalStateException("Game has already started or ended");
            }
            started = true;
            // The wire field is required even for an unlimited game.
            gameDeadline = durationSeconds == 0 ? Instant.parse("9999-12-31T23:59:59Z")
                : clock.instant().plusSeconds(durationSeconds);
            beginTurn();
            broadcast(new GameStartedMessage(new GameStartedMessage.Data(board.rows(), board.cols(),
                gameDeadline.toString(), GameStateMapper.tile(board.spareTile()))));
            broadcast(snapshotInternal());
            order.forEach(color -> nextTreasure(players.get(color)));
            return null;
        });
    }

    /**
     * Validates and executes a gameplay command on the session worker.
     * @param playerId authenticated sender identifier
     * @param command decoded gameplay command
     * @throws GameCommandRejectedException if the command is not permitted
     */
    public void handle(String playerId, Message command) throws GameCommandRejectedException {
        try {
            queue.submit(() -> {
                process(playerId, command);
                return null;
            }).get();
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof GameCommandRejectedException rejected) {
                throw rejected;
            }
            throw new IllegalStateException("Game command failed", exception.getCause());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while processing game command", exception);
        }
    }

    /**
     * Returns a complete immutable public state snapshot for inspection.
     * @return current public game state
     */
    public GameStateUpdateMessage snapshot() {
        return run(this::snapshotInternal);
    }

    /**
     * Treats a connection closed for excessive rejections as an unanswered client (A-22, 9.6).
     * @param playerId affected player identifier
     */
    public void protocolViolation(String playerId) {
        run(() -> {
            PlayerState player = byId.get(playerId);
            if (started && !finished && player != null && player.active) {
                player.connected = false;
                warn(player, PlayerDisconnectedReason.PROTOCOL_VIOLATION);
            }
            return null;
        });
    }

    /**
     * Records transport loss and starts the unanswered-client deadline (A-21).
     * Reconnection itself is handled by the later reconnect feature.
     * @param playerId affected player identifier
     */
    public void connectionLost(String playerId) {
        run(() -> {
            PlayerState player = byId.get(playerId);
            if (started && !finished && player != null && player.active && player.connected) {
                player.connected = false;
                broadcast(new PlayerUpdatedMessage(new PlayerUpdatedMessage.Data(playerId, null, false)));
                player.disconnectTimer = scheduler.schedule(() -> run(() -> {
                    if (!finished && player.active && !player.connected) {
                        warn(player, PlayerDisconnectedReason.TIMEOUT);
                    }
                    return null;
                }), TURN_LIMIT);
            }
            return null;
        });
    }

    /**
     * Removes a player who voluntarily leaves (A-40).
     * @param playerId departing player identifier
     */
    public void leave(String playerId) {
        run(() -> {
            PlayerState player = byId.get(playerId);
            if (started && !finished && player != null && player.active) {
                remove(player, PlayerDisconnectedReason.LEFT);
            }
            return null;
        });
    }

    private void process(String playerId, Message command) throws GameCommandRejectedException {
        PlayerState player = byId.get(playerId);
        PlayerActiveValidator.validate(player != null && player.active && player.connected && !player.warning);
        if (!started || finished) {
            throw new GameCommandRejectedException(ErrorCode.INVALID_TURN_PHASE, "No running game");
        }
        ActiveTurnValidator.validate(playerId, currentPlayer().member.playerId());
        if (!clock.instant().isBefore(turnDeadline)) {
            throw new GameCommandRejectedException(ErrorCode.INVALID_TURN_PHASE, "Turn deadline expired");
        }
        if (command instanceof PushTileMessage push) {
            TurnPhaseValidator.validate(phase, TurnState.WAITING_FOR_PUSH);
            push(player, push.data());
        } else if (command instanceof MoveFigureMessage move) {
            TurnPhaseValidator.validate(phase, TurnState.WAITING_FOR_MOVE);
            move(player, new Position(move.data().targetCoordinates().row(), move.data().targetCoordinates().column()));
        } else if (command instanceof PassMoveMessage) {
            if (phase == TurnState.WAITING_FOR_BONUS_USE) {
                phase = TurnState.WAITING_FOR_MOVE;
                broadcast(snapshotInternal());
            } else {
                TurnPhaseValidator.validate(phase, TurnState.WAITING_FOR_MOVE);
                endTurn(player);
            }
        } else if (command instanceof UseBonusMessage) {
            TurnPhaseValidator.validate(phase, TurnState.WAITING_FOR_BONUS_USE);
            throw new GameCommandRejectedException(ErrorCode.BONUS_NOT_AVAILABLE, "Bonuses are not enabled");
        } else {
            throw new GameCommandRejectedException(ErrorCode.INVALID_COMMAND, "Unsupported game command");
        }
    }

    private void push(PlayerState player, Push request) throws GameCommandRejectedException {
        PushResult result;
        try {
            var direction = edu.mci.labyrinth.core.Direction.valueOf(request.direction().name());
            var push = RuleValidator.validatePushPosition(board, request.rowIndex(), request.columnIndex(), direction);
            result = TilePusher.pushWithPlayers(board, positions, push, request.rotation(), previousPush);
        } catch (InvalidPushException exception) {
            throw new GameCommandRejectedException(ErrorCode.INVALID_PUSH, exception.getMessage());
        }
        board = result.board();
        positions = new EnumMap<>(result.playerPositions());
        previousPush = result.lastPush();
        lastPush = request;
        player.pushes++;
        phase = TurnState.WAITING_FOR_BONUS_USE;
        broadcast(snapshotInternal());
    }

    private void move(PlayerState player, Position target) throws GameCommandRejectedException {
        PlayerColor color = player.member.color();
        int steps;
        try {
            steps = RuleValidator.validateMoveTarget(board, positions, color, target);
        } catch (TargetUnreachableException exception) {
            throw new GameCommandRejectedException(ErrorCode.TARGET_UNREACHABLE, exception.getMessage());
        } catch (PositionOccupiedException exception) {
            throw new GameCommandRejectedException(ErrorCode.POSITION_OCCUPIED, exception.getMessage());
        }
        positions.put(color, target);
        player.steps += steps;
        endTurn(player);
    }

    private void endTurn(PlayerState player) {
        Position position = positions.get(player.member.color());
        Tile tile = board.tileAt(position);
        Treasure target = player.target();
        if (target != null && target.equals(tile.treasure())) {
            Tile[][] tiles = board.tiles();
            tiles[position.row()][position.column()] = new Tile(tile.shape(), tile.rotation(), tile.fixed(), null, tile.bonus());
            board = new Board(board.rows(), board.cols(), tiles, board.spareTile());
            player.collected++;
            broadcast(new TreasureFoundMessage(new TreasureFoundMessage.Data(player.member.playerId(),
                target.id(), 0)));
            nextTreasure(player);
        }
        if (player.target() == null && position.equals(player.home)) {
            finish(GameOverReason.HOME_REACHED_ALL_TREASURES, player);
        } else if (durationSeconds != 0 && !clock.instant().isBefore(gameDeadline)) {
            finish(GameOverReason.TIME_UP, null);
        } else {
            advanceTurn();
        }
    }

    private void nextTreasure(PlayerState player) {
        Treasure target = player.target();
        output.accept(player.member.playerId(), new NextTreasureMessage(new NextTreasureMessage.Data(
            target == null ? null : target.id(),
            player.deck.size() - player.collected)));
    }

    private void beginTurn() {
        phase = TurnState.WAITING_FOR_PUSH;
        turnDeadline = clock.instant().plus(TURN_LIMIT);
        if (turnTimer != null) {
            turnTimer.cancel();
        }
        long generation = ++turnGeneration;
        turnTimer = scheduler.schedule(() -> run(() -> {
            if (!finished && generation == turnGeneration) {
                warn(currentPlayer(), PlayerDisconnectedReason.TIMEOUT);
            }
            return null;
        }), TURN_LIMIT);
    }

    private void advanceTurn() {
        do {
            turnIndex = (turnIndex + 1) % order.size();
        } while (!currentPlayer().active);
        beginTurn();
        broadcast(snapshotInternal());
    }

    private void warn(PlayerState player, PlayerDisconnectedReason reason) {
        if (player.warning) {
            return;
        }
        player.warning = true;
        LOG.warn("Player {}: timeout warning ({})", player.member.playerId(), reason);
        broadcast(new TimeoutWarningMessage(new TimeoutWarningMessage.Data(player.member.playerId(), 3)));
        player.removalTimer = scheduler.schedule(() -> run(() -> {
            if (!finished && player.active) {
                remove(player, reason);
            }
            return null;
        }), WARNING_LIMIT);
    }

    private void remove(PlayerState player, PlayerDisconnectedReason reason) {
        player.active = false;
        LOG.info("Player {} removed from game ({})", player.member.playerId(), reason);
        if (player.disconnectTimer != null) {
            player.disconnectTimer.cancel();
        }
        positions.remove(player.member.color());
        if (player.removalTimer != null) {
            player.removalTimer.cancel();
        }
        broadcast(new PlayerDisconnectedMessage(new PlayerDisconnectedMessage.Data(player.member.playerId(), reason)));
        if (positions.size() < 2) {
            finish(GameOverReason.TOO_FEW_PLAYERS, null);
        } else if (player == currentPlayer()) {
            if (durationSeconds != 0 && !clock.instant().isBefore(gameDeadline)) {
                finish(GameOverReason.TIME_UP, null);
            } else {
                advanceTurn();
            }
        } else {
            broadcast(snapshotInternal());
        }
    }

    private void finish(GameOverReason reason, PlayerState winner) {
        finished = true;
        cancelTimers();
        List<PlayerState> ranked = new ArrayList<>(players.values());
        ranked.sort(Comparator.comparing((PlayerState p) -> p != winner)
            .thenComparing(p -> !p.active)
            .thenComparing(Comparator.comparingInt((PlayerState p) -> p.collected).reversed())
            .thenComparingInt(p -> p.steps));
        List<RankingEntry> ranking = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            PlayerState p = ranked.get(i);
            // Scores are not calculated yet, so the total and all its parts are 0.
            ranking.add(new RankingEntry(i + 1, p.member.playerId(), p.member.username(), 0,
                new GameStats(p.steps, p.pushes, p.collected, 0, List.of()),
                p.active && p.connected, !p.active, new ScoreBreakdown(0, 0)));
        }
        broadcast(new GameOverMessage(new GameOverMessage.Data(reason, ranked.getFirst().member.playerId(), ranking)));
    }

    private GameStateUpdateMessage snapshotInternal() {
        // Only players still in the game are listed, so hasLeft is always false.
        var publicPlayers = order.stream().map(players::get).filter(p -> p.active)
            .map(p -> new GamePlayer(p.member.playerId(), p.member.username(),
                edu.mci.labyrinth.protocol.model.PlayerColor.valueOf(p.member.color().name()),
                GameStateMapper.coordinates(positions.get(p.member.color())), GameStateMapper.coordinates(p.home),
                p.deck.size() - p.collected, List.of(), p.connected, false, false)).toList();
        Position current = positions.get(currentPlayer().member.color());
        var reachable = phase == TurnState.WAITING_FOR_MOVE && current != null
            ? PathFinder.reachablePositions(board, current).stream()
                .filter(p -> p.equals(current) || !positions.containsValue(p))
                .map(GameStateMapper::coordinates).toList()
            : List.<edu.mci.labyrinth.protocol.model.Coordinates>of();
        // Bonuses cannot be activated yet, so there is no active bonus and only one push per turn.
        int remainingPushes = phase == TurnState.WAITING_FOR_PUSH ? 1 : 0;
        CurrentTurnInfo turnInfo = new CurrentTurnInfo(currentPlayer().member.playerId(), phase,
            turnDeadline.toString(), reachable, null, remainingPushes);
        return new GameStateUpdateMessage(new GameStateUpdateMessage.Data(GameStateMapper.board(board, lastPush),
            publicPlayers, turnInfo));
    }

    private PlayerState currentPlayer() {
        return players.get(order.get(turnIndex));
    }

    private void broadcast(Message message) {
        output.accept(null, message);
    }

    private void cancelTimers() {
        turnGeneration++;
        if (turnTimer != null) {
            turnTimer.cancel();
        }
        players.values().forEach(p -> {
            if (p.disconnectTimer != null) {
                p.disconnectTimer.cancel();
            }
            if (p.removalTimer != null) {
                p.removalTimer.cancel();
            }
        });
    }

    private <T> T run(Callable<T> action) {
        try {
            return queue.submit(action).get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while processing game event", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Game event failed", exception.getCause());
        }
    }

    /** Stops the event worker and cancels pending game timers. */
    @Override
    public void close() {
        run(() -> {
            finished = true;
            cancelTimers();
            return null;
        });
        queue.shutdown();
    }

    private static final class PlayerState {
        private final LobbyMember member;
        private final Position home;
        private final List<Treasure> deck;
        private int collected;
        private int pushes;
        private int steps;
        private boolean active = true;
        private boolean connected = true;
        private TaskScheduler.ScheduledTask disconnectTimer;
        private boolean warning;
        private TaskScheduler.ScheduledTask removalTimer;

        private PlayerState(LobbyMember member, Position home, List<Treasure> deck) {
            this.member = member;
            this.home = home;
            this.deck = deck;
        }

        private Treasure target() {
            return collected == deck.size() ? null : deck.get(collected);
        }
    }
}
