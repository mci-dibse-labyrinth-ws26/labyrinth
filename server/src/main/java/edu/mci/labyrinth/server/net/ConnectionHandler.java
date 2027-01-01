package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.core.BoardGenerator;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.InvalidConfigException;
import edu.mci.labyrinth.protocol.codec.InvalidMessageException;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.server.game.GameCommandRejectedException;
import edu.mci.labyrinth.server.game.GameSession;
import edu.mci.labyrinth.server.lobby.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles client connections, lobby membership, command validation
 * and game initialization (Pflichtenheft 4.4, adapter layer).
 *
 * <p>For every incoming text the rate is checked first (V-17), then
 * the message itself (V-01).
 * {@code CONNECT} lets the client join the {@link Lobby} (V-16, F-204);
 * it must arrive within 10 seconds after connecting, and a second
 * {@code CONNECT} on the same connection is rejected (A-47).
 * {@code DISCONNECT} and a closed connection free the seat in the lobby (A-40).
 * During a game they are forwarded to the session instead.
 * After more than {@value #MAX_REJECTIONS} rejected messages the
 * connection is closed (Pflichtenheft 9.6).
 *
 * <p>Game initialization can be triggered by an admin client,
 * the local server operator or automatic start (A-20, F-206).
 * Game-start requests are validated according to V-13, V-14 and V-15.
 *
 * <p>Connection events and game-start operations are synchronized.
 * Gameplay and timer events are processed on the game session worker (AE-3).
 *
 * <p>This class translates between protocol messages and the lobby
 * (AE-4). It does not depend on the WebSocket library;
 * {@link LabyrinthServer} connects it.
 */
public final class ConnectionHandler {

    /**
     * Rejected messages a connection may send before the server closes it (9.6).
     */
    public static final int MAX_REJECTIONS = 50;

    /**
     * Time a client has after connecting to send {@code CONNECT} (A-47).
     */
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

    /**
     * Greeting sent with {@code SERVER_INFO}.
     */
    static final String MOTD = "Willkommen beim Labyrinth-Server der Gruppe 6";

    private static final Logger LOG = LoggerFactory.getLogger(ConnectionHandler.class);

    private final Lobby lobby;
    private final MessageCodec codec;
    private final MessageValidator validator;
    private final InstantSource clock;
    private final TaskScheduler scheduler;
    private final Duration connectTimeout;
    private final String serverVersion;
    private final Map<String, ClientSession> sessions = new ConcurrentHashMap<>();
    // Separate delivery registry: the game worker never acquires the handler monitor.
    private final Map<String, ClientConnection> gameRecipients = new ConcurrentHashMap<>();
    // True on the game worker while it sends a game event, see onClose.
    private final ThreadLocal<Boolean> deliveringGameEvent = ThreadLocal.withInitial(() -> false);
    private GameSession gameSession;
    private boolean stopped;
    private GameSetup gameSetup;
    private GameStartSettings activeGameSettings;
    private static final Duration DEFAULT_LOBBY_COUNTDOWN = Duration.ofSeconds(60);
    private TaskScheduler.ScheduledTask lobbyCountdownTask;
    private long lobbyCountdownGeneration;
    private final boolean autoStartEnabled;
    private final Duration lobbyCountdown;
    private final GameStartSettings defaultGameSettings;

    /**
     * Creates a handler for the given lobby.
     *
     * @param lobby         the lobby players join
     * @param codec         converts between JSON text and protocol messages
     * @param clock         source of the current time for {@code serverTime} and the rate limit
     * @param scheduler     runs the {@code CONNECT} deadline
     * @param serverVersion version reported in {@code SERVER_INFO}
     */
    public ConnectionHandler(Lobby lobby, MessageCodec codec, InstantSource clock,
                             TaskScheduler scheduler, String serverVersion) {
        this(lobby, codec, clock, scheduler, CONNECT_TIMEOUT, serverVersion);
    }

    /**
     * Variant with a shorter deadline, for tests over a real network.
     */
    ConnectionHandler(Lobby lobby, MessageCodec codec, InstantSource clock,
                      TaskScheduler scheduler, Duration connectTimeout, String serverVersion) {

        this(lobby, codec, clock, scheduler, connectTimeout,
            serverVersion, true, DEFAULT_LOBBY_COUNTDOWN);
    }

    /**
     * Creates a handler with configurable automatic game start.
     *
     * @param lobby            the lobby players join
     * @param codec            converts protocol messages
     * @param clock            source of the current time
     * @param scheduler        runs scheduled tasks
     * @param serverVersion    version reported to clients
     * @param autoStartEnabled whether automatic game start is enabled
     * @param lobbyCountdown   countdown before automatic game start
     */
    public ConnectionHandler(Lobby lobby, MessageCodec codec,
                             InstantSource clock, TaskScheduler scheduler,
                             String serverVersion, boolean autoStartEnabled,
                             Duration lobbyCountdown) {

        this(lobby, codec, clock, scheduler, CONNECT_TIMEOUT,
            serverVersion, autoStartEnabled, lobbyCountdown);
    }

    /**
     * Creates a handler with configurable game defaults and autostart.
     *
     * @param lobby               the lobby players join
     * @param codec               converts protocol messages
     * @param clock               source of the current time
     * @param scheduler           runs scheduled tasks
     * @param serverVersion       version reported to clients
     * @param autoStartEnabled    whether autostart is enabled
     * @param lobbyCountdown      countdown before automatic game start
     * @param defaultGameSettings default settings for new games
     */
    public ConnectionHandler(Lobby lobby, MessageCodec codec,
                             InstantSource clock, TaskScheduler scheduler,
                             String serverVersion, boolean autoStartEnabled,
                             Duration lobbyCountdown, GameStartSettings defaultGameSettings) {

        this(lobby, codec, clock, scheduler, CONNECT_TIMEOUT,
            serverVersion, autoStartEnabled, lobbyCountdown,
            defaultGameSettings);
    }

    private ConnectionHandler(Lobby lobby, MessageCodec codec,
                              InstantSource clock, TaskScheduler scheduler,
                              Duration connectTimeout, String serverVersion,
                              boolean autoStartEnabled, Duration lobbyCountdown) {

        this(lobby, codec, clock, scheduler, connectTimeout,
            serverVersion, autoStartEnabled, lobbyCountdown,
            GameStartSettings.defaults(lobby.maxPlayers()));
    }

    private ConnectionHandler(Lobby lobby, MessageCodec codec,
                              InstantSource clock, TaskScheduler scheduler,
                              Duration connectTimeout, String serverVersion,
                              boolean autoStartEnabled, Duration lobbyCountdown,
                              GameStartSettings defaultGameSettings) {

        this.lobby = Objects.requireNonNull(lobby, "Lobby must not be null");
        this.codec = Objects.requireNonNull(codec, "Codec must not be null");
        this.clock = Objects.requireNonNull(clock, "Clock must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "Scheduler must not be null");
        this.connectTimeout = Objects.requireNonNull(connectTimeout, "Timeout must not be null");
        this.serverVersion = Objects.requireNonNull(serverVersion, "Version must not be null");
        this.validator = new MessageValidator(codec);
        this.autoStartEnabled = autoStartEnabled;
        this.lobbyCountdown = Objects.requireNonNull(
            lobbyCountdown, "Lobby countdown must not be null");

        if (lobbyCountdown.compareTo(Duration.ofSeconds(10)) < 0
            || lobbyCountdown.compareTo(Duration.ofSeconds(300)) > 0) {
            throw new IllegalArgumentException(
                "Lobby countdown must be between 10 and 300 seconds");
        }

        this.defaultGameSettings = Objects.requireNonNull(
            defaultGameSettings, "Default game settings must not be null");

        if (defaultGameSettings.maxPlayers() != lobby.maxPlayers()) {
            throw new IllegalArgumentException(
                "Default maximum player count must match lobby capacity");
        }
    }

    /**
     * Registers a new connection, sends {@code SERVER_INFO} right away (F-203) and starts the
     * deadline for {@code CONNECT} (A-47).
     *
     * @param connection the new connection
     */
    public synchronized void onConnect(ClientConnection connection) {
        if (stopped) {
            connection.close(ClientConnection.NORMAL_CLOSURE, "Server stopped");
            return;
        }
        ClientSession session = new ClientSession(connection, clock);
        sessions.put(connection.id(), session);

        send(connection, new ServerInfoMessage(new ServerInfoMessage.Data(
            serverVersion, clock.instant().toString(), MOTD)));

        session.setConnectDeadline(
            scheduler.schedule(() -> onConnectDeadline(session), connectTimeout));
    }

    /**
     * Processes a text received from a connection.
     *
     * @param connection the sending connection
     * @param text       the received text
     */
    public synchronized void onMessage(ClientConnection connection, String text) {
        ClientSession session = sessions.get(connection.id());
        if (session == null || stopped) {
            return;
        }

        process(session, text);
    }

    /**
     * Forgets a closed connection and informs the lobby or the active game (A-21, A-40).
     *
     * <p>If sending fails, the network layer may report the closed connection on the sending
     * thread. When that is the game worker, the work is handed to the scheduler: the worker must
     * not wait for this handler, because the handler may be waiting for the worker (NF-04).
     *
     * @param connection the closed connection
     */
    public void onClose(ClientConnection connection) {
        if (deliveringGameEvent.get()) {
            scheduler.schedule(() -> forgetConnection(connection), Duration.ZERO);
        } else {
            forgetConnection(connection);
        }
    }

    private synchronized void forgetConnection(ClientConnection connection) {
        ClientSession session = sessions.remove(connection.id());

        if (session != null) {
            session.cancelConnectDeadline();
            if (!stopped) {
                disconnect(session, false);
            }
        }
    }

    private synchronized void onConnectDeadline(ClientSession session) {
        if (!stopped && !session.isLoggedIn() && sessions.containsKey(session.connection().id())) {
            LOG.warn("Closing {}: no CONNECT within {} s",
                session.connection().id(), connectTimeout.toSeconds());

            session.connection().close(ClientConnection.POLICY_VIOLATION,
                "No CONNECT within " + connectTimeout.toSeconds() + " s");
        }
    }

    private void process(ClientSession session, String text) {
        if (!session.rateLimiter().tryAcquire()) {
            reject(session, ErrorCode.INVALID_COMMAND, MessageValidator.UNKNOWN_TYPE,
                "Too many messages, at most " + MessageRateLimiter.MAX_MESSAGES_PER_SECOND
                    + " per second");
            return;
        }

        Message command;
        try {
            command = validator.validate(text);
        } catch (InvalidCommandException exception) {
            reject(session, ErrorCode.INVALID_COMMAND, exception.correlationType(),
                exception.getMessage());
            return;
        }

        if (command instanceof ConnectMessage connect) {
            handleConnect(session, connect);
        } else if (command instanceof DisconnectMessage) {
            sessions.remove(session.connection().id());
            session.cancelConnectDeadline();
            disconnect(session, true);
            session.connection().close(ClientConnection.NORMAL_CLOSURE, "Disconnected");
        } else if (!session.isLoggedIn()) {
            reject(session, ErrorCode.PLAYER_NOT_CONNECTED, MessageValidator.typeOf(command),
                "Send CONNECT first");
        } else if (command instanceof StartGameMessage) {
            handleStartGame(session);
        } else {
            if (gameSession == null) {
                reject(session, ErrorCode.INVALID_TURN_PHASE, MessageValidator.typeOf(command),
                    "No running game");
                return;
            }
            try {
                gameSession.handle(session.member().playerId(), command);
            } catch (GameCommandRejectedException exception) {
                reject(session, exception.errorCode(), MessageValidator.typeOf(command),
                    exception.getMessage());
            }
        }
    }

    private void handleConnect(ClientSession session, ConnectMessage connect) {
        if (session.isLoggedIn()) {
            reject(session, ErrorCode.INVALID_COMMAND, "CONNECT",
                "This connection is already logged in");
            return;
        }

        String username = connect.data().username();
        LobbyMember member;
        try {
            member = lobby.join(username);
        } catch (LoginRejectedException exception) {
            reject(session, errorCodeFor(exception.reason()), "CONNECT", exception.getMessage());
            return;
        }

        session.logIn(member);
        session.cancelConnectDeadline();
        LOG.info("Player {} joined as {}", member.username(), member.color());
        send(session.connection(), new ConnectAckMessage(new ConnectAckMessage.Data(
            member.playerId(),
            member.username(),
            PlayerColor.valueOf(member.color().name()),
            lobby.isAdmin(member.playerId()),
            member.identifierToken())));

        broadcastLobbyState();
        updateLobbyCountdown();
    }

    private void handleStartGame(ClientSession session) {
        try {
            StartGameAdminValidator.validate(
                lobby, session.member().playerId());

            // START_GAME carries no settings, so the game starts with those of the server.
            startGame(defaultGameSettings);

        } catch (GameStartRejectedException exception) {
            ErrorCode code = switch (exception.reason()) {
                case NOT_ADMIN -> ErrorCode.NOT_ADMIN;
                case NOT_ENOUGH_PLAYERS -> ErrorCode.NOT_ENOUGH_PLAYERS;
                case GAME_ALREADY_STARTED -> ErrorCode.INVALID_TURN_PHASE;
            };

            reject(session, code, "START_GAME", exception.getMessage());

        } catch (InvalidConfigException exception) {
            reject(session, ErrorCode.INVALID_CONFIG,
                "START_GAME", exception.getMessage());
        }
    }

    /**
     * Validates the configuration and initializes a new game.
     */
    private void startGame(GameStartSettings settings)
        throws GameStartRejectedException {

        if (lobby.isGameRunning()) {
            throw new GameStartRejectedException(
                GameStartRejectedException.Reason.GAME_ALREADY_STARTED,
                "Game is already running");
        }

        List<LobbyMember> members = lobby.members();

        StartGamePlayerCountValidator.validate(members.size());

        GameConfig config = settings.validateForPlayers(members.size());

        var colors = members.stream()
            .map(LobbyMember::color)
            .toList();

        long seed = ThreadLocalRandom.current().nextLong();

        GameSetup setup = BoardGenerator.generate(config, colors, seed);

        gameSetup = setup;
        activeGameSettings = settings;

        lobby.setGameRunning(true);
        cancelLobbyCountdown();

        LOG.info("Game started with {} players, seed {}",
            members.size(), seed);

        broadcastLobbyState();
        sessions.values().stream().filter(ClientSession::isLoggedIn).forEach(session ->
            gameRecipients.put(session.member().playerId(), session.connection()));
        gameSession = new GameSession(setup, members, settings, clock, scheduler, this::deliverGameEvent);
        gameSession.start();
    }

    /**
     * Starts a game using the server settings (A-20, F-206).
     *
     * @return true if the game was started successfully
     */
    public synchronized boolean startGameFromServer() {
        if (stopped) {
            return false;
        }
        try {
            startGame(defaultGameSettings);
            return true;

        } catch (GameStartRejectedException | InvalidConfigException exception) {
            LOG.warn("Server game start rejected: {}", exception.getMessage());
            return false;
        }
    }

    /**
     * Returns the initial state of the current game.
     *
     * @return the generated game setup, or null before a successful start
     */
    synchronized GameSetup gameSetup() {
        return gameSetup;
    }

    /**
     * Returns the configuration of the current game.
     *
     * @return the active settings, or null before a successful start
     */
    synchronized GameStartSettings activeGameSettings() {
        return activeGameSettings;
    }

    private void updateLobbyCountdown() {
        int playerCount = lobby.members().size();

        if (!autoStartEnabled
            || lobby.isGameRunning()
            || playerCount < GameConfig.MIN_PLAYERS) {
            cancelLobbyCountdown();
            return;
        }

        if (playerCount == GameConfig.MAX_PLAYERS) {
            cancelLobbyCountdown();
            startGameFromServer();
            return;
        }

        if (lobbyCountdownTask == null) {
            long generation = ++lobbyCountdownGeneration;

            lobbyCountdownTask = scheduler.schedule(
                () -> onLobbyCountdownExpired(generation),
                lobbyCountdown);

            LOG.info("Lobby countdown started");
        }
    }

    private void cancelLobbyCountdown() {
        lobbyCountdownGeneration++;

        if (lobbyCountdownTask != null) {
            lobbyCountdownTask.cancel();
            lobbyCountdownTask = null;

            LOG.info("Lobby countdown cancelled");
        }
    }

    private synchronized void onLobbyCountdownExpired(long generation) {
        if (generation != lobbyCountdownGeneration
            || lobbyCountdownTask == null) {
            return;
        }

        lobbyCountdownTask = null;

        if (!lobby.isGameRunning()
            && lobby.members().size() >= GameConfig.MIN_PLAYERS) {
            startGameFromServer();
        }
    }

    /** Stops the active game worker and cancels all handler deadlines. */
    public synchronized void shutdown() {
        if (stopped) {
            return;
        }
        stopped = true;
        cancelLobbyCountdown();
        sessions.values().forEach(ClientSession::cancelConnectDeadline);
        if (gameSession != null) {
            gameSession.close();
        }
        gameRecipients.clear();
    }

    private void disconnect(ClientSession session, boolean voluntary) {
        if (gameSession == null || !session.isLoggedIn()) {
            leaveLobby(session);
            return;
        }
        String playerId = session.member().playerId();
        gameRecipients.remove(playerId);
        session.logOut();
        if (voluntary) {
            gameSession.leave(playerId);
        } else {
            gameSession.connectionLost(playerId);
        }
    }

    // Called on the session worker; never synchronize on this handler here.
    private void deliverGameEvent(String recipient, Message message) {
        deliveringGameEvent.set(true);
        try {
            if (recipient == null) {
                gameRecipients.values().forEach(connection -> sendGameEvent(connection, message));
            } else {
                ClientConnection connection = gameRecipients.get(recipient);
                if (connection != null) {
                    sendGameEvent(connection, message);
                }
            }
        } finally {
            deliveringGameEvent.remove();
        }
    }

    private void sendGameEvent(ClientConnection connection, Message message) {
        try {
            send(connection, message);
        } catch (RuntimeException exception) {
            LOG.warn("Could not deliver game event to {}", connection.id(), exception);
        }
    }

    private void leaveLobby(ClientSession session) {
        if (session.isLoggedIn()) {
            LobbyMember member = session.member();
            lobby.leave(member.playerId());
            session.logOut();
            LOG.info("Player {} left the lobby", member.username());

            broadcastLobbyState();
            updateLobbyCountdown();
        }
    }

    /**
     * Broadcasts the current lobby state to all logged-in players (F-205).
     */
    private void broadcastLobbyState() {
        List<LobbyPlayer> players = lobby.members().stream()
            .map(member -> new LobbyPlayer(
                member.playerId(),
                member.username(),
                PlayerColor.valueOf(member.color().name()),
                lobby.isAdmin(member.playerId()),
                false,
                true))
            .toList();

        boolean canStart = players.size() >= GameConfig.MIN_PLAYERS
            && !lobby.isGameRunning();

        LobbyStateMessage message = new LobbyStateMessage(
            new LobbyStateMessage.Data(players, canStart));

        for (ClientSession session : sessions.values()) {
            if (session.isLoggedIn()) {
                send(session.connection(), message);
            }
        }
    }

    private void reject(ClientSession session, ErrorCode code, String correlationType,
                        String message) {
        LOG.warn("Rejected {} from {}: {} ({})", correlationType, session.connection().id(),
            code, message);
        send(session.connection(),
            new ErrorMessage(new ErrorMessage.Data(code, correlationType, message)));

        if (session.countRejection() > MAX_REJECTIONS) {
            LOG.warn("Closing {} after more than {} rejected messages",
                session.connection().id(), MAX_REJECTIONS);
            sessions.remove(session.connection().id());
            session.cancelConnectDeadline();
            if (gameSession != null && session.isLoggedIn()) {
                String playerId = session.member().playerId();
                gameRecipients.remove(playerId);
                session.logOut();
                gameSession.protocolViolation(playerId);
            } else {
                leaveLobby(session);
            }
            session.connection().close(ClientConnection.POLICY_VIOLATION,
                "Too many rejected messages");
        }
    }

    private static ErrorCode errorCodeFor(LoginRejectedException.Reason reason) {
        return switch (reason) {
            case GAME_ALREADY_STARTED -> ErrorCode.GAME_ALREADY_STARTED;
            case LOBBY_FULL -> ErrorCode.LOBBY_FULL;
            case USERNAME_TAKEN -> ErrorCode.USERNAME_TAKEN;
            case INVALID_USERNAME -> ErrorCode.INVALID_COMMAND;
        };
    }

    private void send(ClientConnection connection, Message message) {
        try {
            connection.send(codec.encode(message));
        } catch (InvalidMessageException exception) {
            throw new IllegalStateException("Server message could not be encoded", exception);
        }
    }
}
