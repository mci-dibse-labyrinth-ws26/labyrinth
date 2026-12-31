package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.GameStateMapper;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.event.AchievementUnlockedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusCollectedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusSpawnedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusUsedMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.TimeoutWarningMessage;
import edu.mci.labyrinth.protocol.message.event.TreasureFoundMessage;
import edu.mci.labyrinth.protocol.model.CurrentTurnInfo;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.RankingEntry;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.collections.ObservableSet;

/**
 * View model of the game view: board, spare tile, figures, start corners, players with their
 * remaining treasures and bonuses, own target, times and events (F-305), and the input of the
 * own turn (F-306, UC-06).
 *
 * <p>The state comes from the game server: every {@code GAME_STATE_UPDATE} replaces it
 * completely (Pflichtenheft 9.1), the own target comes with {@code NEXT_TREASURE}. The board is
 * translated into the model of the core with {@link GameStateMapper}, so the view draws it like
 * any other board. Remaining times are computed from {@code turnEndTime} and
 * {@code gameEndTime}, corrected by the difference between the clocks of server and client
 * (A-39); the view calls {@link #refreshTimes()} once a second.
 *
 * <p>In the push phase of the own turn the player turns the spare tile and chooses an insertion
 * point; the core computes the board after the push as preview, including the fields the own
 * figure could reach then (M-10). The insertion point blocked by the last push ({@code lastPush},
 * A-08) cannot be chosen. Confirming sends {@code PUSH_TILE}; the server decides and answers with
 * a new state or an error.
 *
 * <p>The client does not offer bonuses yet, so the bonus phase of the own turn
 * ({@code WAITING_FOR_BONUS_USE}) is skipped at once with {@code PASS_MOVE}, once per phase.
 *
 * <p>In the move phase the fields of {@code reachablePositions} are highlighted; choosing one
 * sends {@code MOVE_FIGURE}, staying sends {@code PASS_MOVE} (A-10). If a server sends no
 * reachable fields, the core computes them (A-33).
 *
 * <p>The event list names every event of the game in German (F-308, {@link GameEventTexts}):
 * the messages of the server, and pushes and moves, which the client reads from the difference
 * between two game states. A rejected command is shown as message until the next action.
 *
 * <p>With {@code GAME_OVER} the input ends and the ranking with the key figures of every player
 * is shown (F-310). If the connection to the server breaks, the last state stays visible, the
 * input ends and the loss is reported (F-308).
 */
public final class GameViewModel {

    /** What the own player can do at the moment. */
    public enum Phase {

        /** Another player is on the move, or the client waits for the server. */
        WAITING,

        /** The own player turns the spare tile and pushes it in. */
        PUSH,

        /** The own player moves the figure or stays. */
        MOVE,

        /** The game is over; the ranking is shown. */
        OVER
    }

    /**
     * Remaining time from which a game counts as unlimited: the standard sends start plus
     * 24 hours for a game without time limit; one minute allows for the delay of the message.
     */
    static final Duration UNLIMITED_GAME = Duration.ofHours(24).minusMinutes(1);

    /** Shown as remaining game time of a game without time limit. */
    static final String UNLIMITED_TEXT = "unbegrenzt";

    /** Shown as own target before the server sent it. */
    static final String UNKNOWN_TARGET_TEXT = "unbekannt";

    /** Shown as own target once all treasures are found (A-14). */
    static final String HOME_TARGET_TEXT = "Zurück zur Startecke";

    /** Shown while the client waits for the first game state. */
    static final String WAITING_FOR_STATE_TEXT = "Warte auf den Spielstand des Servers …";

    /** Shown in the own push phase before an insertion point is chosen. */
    static final String CHOOSE_PUSH_TEXT =
            "Du bist am Zug: Schiebegang drehen und einen Einschubpfeil wählen.";

    /** Shown in the own push phase while the preview of a push is shown. */
    static final String CONFIRM_PUSH_TEXT =
            "Vorschau: mit „Einschieben“ bestätigen oder einen anderen Pfeil wählen.";

    /** Shown in the own move phase. */
    static final String CHOOSE_FIELD_TEXT =
            "Du bist am Zug: ein hervorgehobenes Feld wählen oder stehen bleiben.";

    /** Shown after a command was sent until the server answers. */
    static final String WAITING_FOR_SERVER_TEXT = "Warte auf den Server …";

    /** Shown once the game is over. */
    static final String GAME_OVER_TEXT = "Die Partie ist beendet.";

    /** Largest number of entries in the event list; older ones are dropped. */
    static final int MAX_EVENTS = 200;

    /** Shown when the server sends a game state the client cannot draw. */
    static final String UNREADABLE_STATE_TEXT =
            "Der Spielstand des Servers kann nicht dargestellt werden.";

    private static final System.Logger LOG = System.getLogger(GameViewModel.class.getName());

    private final Navigator navigator;
    private final ClientSession session;
    private final GameServerClient client;
    private final InstantSource clock;
    private final String ownId;
    private final int rows;
    private final int cols;
    private final List<Push> insertionPoints;

    private final ReadOnlyObjectWrapper<Board> board = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Tile> spareTile = new ReadOnlyObjectWrapper<>();
    private final ObservableMap<PlayerColor, Position> figurePositions =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final ObservableMap<PlayerColor, Position> homePositions =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final ObservableMap<PlayerColor, Integer> remainingTreasures =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final ObservableMap<PlayerColor, List<BonusType>> bonusInventory =
            FXCollections.observableMap(new EnumMap<>(PlayerColor.class));
    private final ObservableList<PlayerInfo> players = FXCollections.observableArrayList();
    private final ReadOnlyObjectWrapper<PlayerColor> currentPlayer = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Phase> phase = new ReadOnlyObjectWrapper<>(Phase.WAITING);
    private final ReadOnlyBooleanWrapper waitingForServer = new ReadOnlyBooleanWrapper();
    private final ReadOnlyObjectWrapper<Push> selectedPush = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Push> blockedPush = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyBooleanWrapper canRotate = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canPush = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canPass = new ReadOnlyBooleanWrapper();
    private final ObservableSet<Position> reachablePositions = FXCollections.observableSet();
    // One read-only view each: such a view listens to its map only weakly, so it has to live
    // as long as the view model for listeners of the view to keep working.
    private final ObservableMap<PlayerColor, Position> readOnlyFigures =
            FXCollections.unmodifiableObservableMap(figurePositions);
    private final ObservableMap<PlayerColor, Position> readOnlyHomes =
            FXCollections.unmodifiableObservableMap(homePositions);
    private final ObservableMap<PlayerColor, Integer> readOnlyTreasures =
            FXCollections.unmodifiableObservableMap(remainingTreasures);
    private final ObservableMap<PlayerColor, List<BonusType>> readOnlyBonuses =
            FXCollections.unmodifiableObservableMap(bonusInventory);
    private final ObservableSet<Position> readOnlyReachable =
            FXCollections.unmodifiableObservableSet(reachablePositions);
    private final ReadOnlyStringWrapper statusText =
            new ReadOnlyStringWrapper(WAITING_FOR_STATE_TEXT);
    private final ReadOnlyObjectWrapper<PlayerColor> ownColor = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<Treasure> ownTarget = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyStringWrapper ownTargetText =
            new ReadOnlyStringWrapper(UNKNOWN_TARGET_TEXT);
    private final ReadOnlyBooleanWrapper unlimitedGame = new ReadOnlyBooleanWrapper();
    private final ReadOnlyIntegerWrapper turnSecondsLeft = new ReadOnlyIntegerWrapper();
    private final ReadOnlyIntegerWrapper gameSecondsLeft = new ReadOnlyIntegerWrapper();
    private final ReadOnlyStringWrapper turnTimeText = new ReadOnlyStringWrapper();
    private final ReadOnlyStringWrapper gameTimeText = new ReadOnlyStringWrapper();
    private final ObservableList<String> events = FXCollections.observableArrayList();
    private final ReadOnlyStringWrapper errorMessage = new ReadOnlyStringWrapper("");
    private final ReadOnlyBooleanWrapper gameOver = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper connected = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper resultText = new ReadOnlyStringWrapper("");
    private final ObservableList<RankingRow> ranking = FXCollections.observableArrayList();

    /** Names of all players seen in this game by id, kept for players who left. */
    private final Map<String, String> names = new HashMap<>();
    /** Colors of all players seen in this game by id, kept for players who left. */
    private final Map<String, PlayerColor> colors = new HashMap<>();
    private final Instant gameEnd;
    private Instant turnEnd;
    private GameStateUpdateMessage.Data lastState;

    /** Board and figures as the server sent them last; the shown ones may be a preview. */
    private Board serverBoard;
    private Map<PlayerColor, Position> serverFigures = Map.of();
    private List<Position> serverReachable = List.of();
    /** Spare tile as the server sent it last. */
    private Tile serverSpare;
    /** Orientation of the spare tile as the server counts it, the base of {@code PUSH_TILE}. */
    private int serverSpareRotation;
    /** Quarter turns clockwise the player has added to the spare tile. */
    private int spareTurns;
    /** The push the server sent as {@code lastPush}; its opposite is blocked (A-08). */
    private Push lastPush;
    /** Turn and phase in which the last command was sent; a new one ends the waiting. */
    private String sentInPhase;
    /** Bonus phase that was skipped last, so it is skipped only once. */
    private String skippedBonusPhase;
    /** Move phase whose move was already named, by a found treasure before the next state. */
    private String namedMove;

    private final Consumer<Message> messageListener = this::onMessage;
    private final ChangeListener<GameServerClient.State> stateListener =
            (obs, old, state) -> onConnectionChanged(state);

    /**
     * Creates the view model for the game the client has joined and shows the state it has
     * received so far.
     *
     * @param navigator navigation between the screens
     * @param session shared state, cleared when the game is left
     * @param client connection to the game server with the running game
     * @param clock own clock for the remaining times
     * @throws IllegalStateException if the client has not received {@code GAME_STARTED}
     */
    public GameViewModel(Navigator navigator, ClientSession session, GameServerClient client,
            InstantSource clock) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.client = Objects.requireNonNull(client, "Client");
        this.clock = Objects.requireNonNull(clock, "Clock");
        GameStartedMessage.Data start = client.gameStartProperty().get();
        if (start == null) {
            throw new IllegalStateException("The client has not joined a game");
        }
        ownId = client.ownPlayerId();
        rows = start.rows();
        cols = start.cols();
        insertionPoints = insertionPoints(rows, cols);
        connected.set(client.stateProperty().get() == GameServerClient.State.IN_GAME);
        if (client.loginProperty().get() != null) {
            ownColor.set(GameStateMapper.color(client.loginProperty().get().playerColor()));
        }

        gameEnd = parseTime(start.gameEndTime());
        unlimitedGame.set(gameEnd == null
                || Duration.between(serverNow(), gameEnd).compareTo(UNLIMITED_GAME) >= 0);
        turnTimeText.bind(Bindings.createStringBinding(
                () -> formatSeconds(turnSecondsLeft.get()), turnSecondsLeft));
        gameTimeText.bind(Bindings.createStringBinding(
                () -> unlimitedGame.get() ? UNLIMITED_TEXT : formatSeconds(gameSecondsLeft.get()),
                unlimitedGame, gameSecondsLeft));

        addEvent("Die Partie hat begonnen: " + rows + " × " + cols + " Felder.");
        showSpareTile(start);
        if (client.gameStateProperty().get() != null) {
            showState(client.gameStateProperty().get());
        }
        if (client.nextTreasureProperty().get() != null) {
            showTarget(client.nextTreasureProperty().get());
        }
        if (client.gameOverProperty().get() != null) {
            showResult(client.gameOverProperty().get());
        }
        refreshTimes();
        updateInput();
        client.addMessageListener(messageListener);
        client.stateProperty().addListener(stateListener);
    }

    /**
     * Returns the board as the server sent it last.
     *
     * @return read-only property of the board, {@code null} until the first game state
     */
    public ReadOnlyObjectProperty<Board> boardProperty() {
        return board.getReadOnlyProperty();
    }

    /**
     * Returns the spare tile outside the board.
     *
     * @return read-only property of the spare tile
     */
    public ReadOnlyObjectProperty<Tile> spareTileProperty() {
        return spareTile.getReadOnlyProperty();
    }

    /**
     * Returns the field of every figure on the board. Figures of removed players are gone.
     *
     * @return unmodifiable observable map from player color to position
     */
    public ObservableMap<PlayerColor, Position> figurePositions() {
        return readOnlyFigures;
    }

    /**
     * Returns the start corner of every player ({@code homePosition}, A-06).
     *
     * @return unmodifiable observable map from player color to start corner
     */
    public ObservableMap<PlayerColor, Position> homePositions() {
        return readOnlyHomes;
    }

    /**
     * Returns how many treasures every player still has to find.
     *
     * @return unmodifiable observable map from player color to number of treasures
     */
    public ObservableMap<PlayerColor, Integer> remainingTreasures() {
        return readOnlyTreasures;
    }

    /**
     * Returns the bonuses every player holds ({@code availableBonuses}, F-305).
     *
     * @return unmodifiable observable map from player color to bonuses, empty lists included
     */
    public ObservableMap<PlayerColor, List<BonusType>> bonusInventory() {
        return readOnlyBonuses;
    }

    /**
     * Returns the players still in the game, in the order the server sends them.
     *
     * @return observable list of players
     */
    public ObservableList<PlayerInfo> players() {
        return players;
    }

    /**
     * Returns the player whose turn it is.
     *
     * @return read-only property of the current player's color, {@code null} if unknown
     */
    public ReadOnlyObjectProperty<PlayerColor> currentPlayerProperty() {
        return currentPlayer.getReadOnlyProperty();
    }

    /**
     * Returns what the own player can do at the moment.
     *
     * @return read-only property of the phase
     */
    public ReadOnlyObjectProperty<Phase> phaseProperty() {
        return phase.getReadOnlyProperty();
    }

    /**
     * Returns whether a command was sent and the answer of the server is still missing. No
     * further input is taken meanwhile.
     *
     * @return read-only property, {@code true} while waiting for the server
     */
    public ReadOnlyBooleanProperty waitingForServerProperty() {
        return waitingForServer.getReadOnlyProperty();
    }

    /**
     * Returns the insertion point chosen for the preview.
     *
     * @return read-only property of the chosen push, {@code null} without choice
     */
    public ReadOnlyObjectProperty<Push> selectedPushProperty() {
        return selectedPush.getReadOnlyProperty();
    }

    /**
     * Returns the insertion point blocked by the last push: the same row or column from the
     * other side (A-08, F-305).
     *
     * @return read-only property of the blocked push, {@code null} before the first push
     */
    public ReadOnlyObjectProperty<Push> blockedPushProperty() {
        return blockedPush.getReadOnlyProperty();
    }

    /**
     * Returns whether the spare tile can be turned now.
     *
     * @return read-only property, {@code true} in the own push phase
     */
    public ReadOnlyBooleanProperty canRotateProperty() {
        return canRotate.getReadOnlyProperty();
    }

    /**
     * Returns whether the chosen push can be sent now.
     *
     * @return read-only property, {@code true} in the own push phase with a chosen insertion
     *     point
     */
    public ReadOnlyBooleanProperty canPushProperty() {
        return canPush.getReadOnlyProperty();
    }

    /**
     * Returns whether the own figure can stay where it is now ({@code PASS_MOVE}).
     *
     * @return read-only property, {@code true} in the own move phase
     */
    public ReadOnlyBooleanProperty canPassProperty() {
        return canPass.getReadOnlyProperty();
    }

    /**
     * Returns the fields to highlight as reachable for the own figure: in the preview of a push
     * the fields it could reach after the push, in the move phase the fields it can move to
     * (M-10, F-306).
     *
     * @return unmodifiable observable set of fields
     */
    public ObservableSet<Position> reachablePositions() {
        return readOnlyReachable;
    }

    /**
     * Returns what the player should do next, or whose turn it is.
     *
     * @return read-only property of the German hint
     */
    public ReadOnlyStringProperty statusTextProperty() {
        return statusText.getReadOnlyProperty();
    }

    /**
     * Returns the color of the own player.
     *
     * @return read-only property of the own color, {@code null} if unknown
     */
    public ReadOnlyObjectProperty<PlayerColor> ownColorProperty() {
        return ownColor.getReadOnlyProperty();
    }

    /**
     * Returns the treasure the own player searches next; other players' targets stay hidden
     * (A-05, NF-06).
     *
     * @return read-only property of the own target, {@code null} before it is known and once
     *     the player has to return to the start corner
     */
    public ReadOnlyObjectProperty<Treasure> ownTargetProperty() {
        return ownTarget.getReadOnlyProperty();
    }

    /**
     * Returns the own target as text: the name of the treasure, or the way back
     * to the start corner after the last treasure.
     *
     * @return read-only property of the German text
     */
    public ReadOnlyStringProperty ownTargetTextProperty() {
        return ownTargetText.getReadOnlyProperty();
    }

    /**
     * Returns the remaining time of the current turn.
     *
     * @return read-only property of the remaining seconds, never negative
     */
    public ReadOnlyIntegerProperty turnSecondsLeftProperty() {
        return turnSecondsLeft.getReadOnlyProperty();
    }

    /**
     * Returns the remaining time of the current turn as text.
     *
     * @return read-only property in the form {@code m:ss}
     */
    public ReadOnlyStringProperty turnTimeTextProperty() {
        return turnTimeText.getReadOnlyProperty();
    }

    /**
     * Returns whether the game has no time limit.
     *
     * @return read-only property, {@code true} for an unlimited game
     */
    public ReadOnlyBooleanProperty unlimitedGameProperty() {
        return unlimitedGame.getReadOnlyProperty();
    }

    /**
     * Returns the remaining game time; meaningless for an unlimited game.
     *
     * @return read-only property of the remaining seconds, never negative
     */
    public ReadOnlyIntegerProperty gameSecondsLeftProperty() {
        return gameSecondsLeft.getReadOnlyProperty();
    }

    /**
     * Returns the remaining game time as text.
     *
     * @return read-only property in the form {@code m:ss} or {@code unbegrenzt}
     */
    public ReadOnlyStringProperty gameTimeTextProperty() {
        return gameTimeText.getReadOnlyProperty();
    }

    /**
     * Returns the events of the game, oldest first (F-308).
     *
     * @return observable list of German event texts
     */
    public ObservableList<String> events() {
        return events;
    }

    /**
     * Returns why the server rejected the last command (F-308).
     *
     * @return read-only property of the German message, empty without error
     */
    public ReadOnlyStringProperty errorMessageProperty() {
        return errorMessage.getReadOnlyProperty();
    }

    /**
     * Returns whether the client is still connected to the game server.
     *
     * @return read-only property, {@code false} once the connection is lost
     */
    public ReadOnlyBooleanProperty connectedProperty() {
        return connected.getReadOnlyProperty();
    }

    /**
     * Returns whether the game is over ({@code GAME_OVER}).
     *
     * @return read-only property, {@code true} once the ranking is known
     */
    public ReadOnlyBooleanProperty gameOverProperty() {
        return gameOver.getReadOnlyProperty();
    }

    /**
     * Returns why the game ended and who won (F-310).
     *
     * @return read-only property of the German text, empty while the game runs
     */
    public ReadOnlyStringProperty resultTextProperty() {
        return resultText.getReadOnlyProperty();
    }

    /**
     * Returns the final ranking with the key figures of every player, in the order of the
     * server (F-310).
     *
     * @return observable list of lines, empty while the game runs
     */
    public ObservableList<RankingRow> ranking() {
        return ranking;
    }

    /**
     * Returns where the spare tile can be pushed in, shown as arrows around the board.
     *
     * @return unmodifiable list of pushes
     */
    public List<Push> insertionPoints() {
        return insertionPoints;
    }

    /**
     * Turns the spare tile a quarter clockwise (A-07). Only possible in the own push phase.
     */
    public void rotateSpareTile() {
        turnSpareTile(1);
    }

    /**
     * Turns the spare tile a quarter counterclockwise. Only possible in the own push phase.
     */
    public void rotateSpareTileBack() {
        turnSpareTile(3);
    }

    /**
     * Chooses an insertion point and shows the board after the push as preview (M-10). Only
     * possible in the own push phase; the insertion point blocked by the last push cannot be
     * chosen (A-08).
     *
     * @param push one of the {@link #insertionPoints()}
     * @return {@code true} if the insertion point is chosen now
     */
    public boolean selectInsertion(Push push) {
        if (!canRotate.get() || push == null || !insertionPoints.contains(push)
                || push.equals(blockedPush.get())) {
            return false;
        }
        selectedPush.set(push);
        showBoard();
        updateInput();
        return true;
    }

    /**
     * Sends the chosen push with the current orientation of the spare tile ({@code PUSH_TILE},
     * F-306). Nothing happens without a chosen insertion point or outside the own push phase.
     */
    public void confirmPush() {
        if (!canPush.get()) {
            return;
        }
        int rotation = (serverSpareRotation + spareTurns) % 4;
        if (client.pushTile(GameStateMapper.command(selectedPush.get(), rotation, rows, cols))) {
            startWaiting();
        }
    }

    /**
     * Moves the own figure to a field ({@code MOVE_FIGURE}, F-306). Only possible in the own
     * move phase and only to a highlighted field; choosing the own field stays there (A-10).
     *
     * @param field the field the player clicked
     * @return {@code true} if the move was sent
     */
    public boolean chooseField(Position field) {
        if (!canPass.get() || field == null) {
            return false;
        }
        if (reachablePositions.contains(field)) {
            if (client.moveFigure(GameStateMapper.coordinates(field))) {
                startWaiting();
                return true;
            }
            return false;
        }
        if (field.equals(serverFigures.get(ownColor.get()))) {
            passMove();
            return true;
        }
        return false;
    }

    /**
     * Ends the move without moving the figure ({@code PASS_MOVE}, A-10). Only possible in the
     * own move phase.
     */
    public void passMove() {
        if (canPass.get() && client.passMove()) {
            startWaiting();
        }
    }

    /**
     * Recomputes the remaining times of turn and game from the current time. Called by the view
     * once a second.
     */
    public void refreshTimes() {
        Instant now = serverNow();
        turnSecondsLeft.set(turnEnd == null ? 0 : secondsBetween(now, turnEnd));
        if (!unlimitedGame.get()) {
            gameSecondsLeft.set(secondsBetween(now, gameEnd));
        }
    }

    /**
     * Leaves the game with {@code DISCONNECT} and returns to the server selection.
     */
    public void leave() {
        dispose();
        client.disconnect();
        session.players().clear();
        session.ownColorProperty().set(null);
        navigator.resetTo(Screen.CONNECTION);
    }

    /**
     * Stops listening to the client. Called when the screen is left.
     */
    public void dispose() {
        client.removeMessageListener(messageListener);
        client.stateProperty().removeListener(stateListener);
    }

    /**
     * Lists every push into a movable row or column, that is every odd index, from both sides.
     *
     * <p>A board with {@code n} rows and {@code m} columns has
     * {@code 2 * (n / 2 + m / 2)} insertion points (Pflichtenheft 6, figure 3).
     *
     * @param rows number of rows of the board
     * @param cols number of columns of the board
     * @return pushes ordered by rows first, then columns
     */
    public static List<Push> insertionPoints(int rows, int cols) {
        List<Push> pushes = new ArrayList<>();
        for (int row = 1; row < rows; row += 2) {
            pushes.add(new Push(row, Direction.RIGHT));
            pushes.add(new Push(row, Direction.LEFT));
        }
        for (int col = 1; col < cols; col += 2) {
            pushes.add(new Push(col, Direction.DOWN));
            pushes.add(new Push(col, Direction.UP));
        }
        return List.copyOf(pushes);
    }

    /**
     * Formats a number of seconds as minutes and seconds.
     *
     * @param seconds number of seconds, not negative
     * @return text in the form {@code m:ss}
     */
    public static String formatSeconds(int seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("Seconds must not be negative");
        }
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    /**
     * Returns the German name of a player color.
     *
     * @param color the player color
     * @return the color name, for example {@code Rot}
     */
    public static String colorName(PlayerColor color) {
        return switch (color) {
            case RED -> "Rot";
            case BLUE -> "Blau";
            case GREEN -> "Grün";
            case YELLOW -> "Gelb";
        };
    }

    /**
     * Returns the whole seconds from one time to another, rounded up and never negative.
     *
     * @param now the current time
     * @param end the end of the period
     * @return remaining seconds, {@code 0} if the end has passed
     */
    static int secondsBetween(Instant now, Instant end) {
        long millis = Duration.between(now, end).toMillis();
        if (millis <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (millis + 999) / 1000);
    }

    private void onMessage(Message message) {
        if (message instanceof GameStateUpdateMessage update) {
            showState(update.data());
        } else if (message instanceof NextTreasureMessage treasure) {
            showTarget(treasure.data());
            addEvent(GameEventTexts.nextTarget(treasure.data().treasureId() == null
                    ? null : ownTargetText.get()));
        } else if (message instanceof ErrorMessage error) {
            // The state is unchanged; the player may try again (F-212).
            sentInPhase = null;
            waitingForServer.set(false);
            errorMessage.set(ErrorTexts.forCode(error.data().errorCode()));
            addEvent(GameEventTexts.rejected(error.data().errorCode()));
            updateInput();
        } else if (message instanceof TreasureFoundMessage found) {
            String id = found.data().playerId();
            nameMoveToTreasure(id, found.data().treasureId());
            addEvent(GameEventTexts.treasureFound(nameOf(id), isOwn(id),
                    treasureName(found.data().treasureId())));
        } else if (message instanceof TimeoutWarningMessage warning) {
            String id = warning.data().playerId();
            addEvent(GameEventTexts.timeoutWarning(nameOf(id), isOwn(id),
                    warning.data().countdownSeconds()));
        } else if (message instanceof PlayerDisconnectedMessage removed) {
            String id = removed.data().playerId();
            addEvent(GameEventTexts.playerRemoved(nameOf(id), isOwn(id), removed.data().reason()));
        } else if (message instanceof PlayerUpdatedMessage updated) {
            showPlayerUpdate(updated.data());
        } else if (message instanceof GameOverMessage over) {
            showResult(over.data());
        } else {
            showBonusEvent(message);
        }
    }

    /** Ends the input once the connection is lost; the last state stays visible. */
    private void onConnectionChanged(GameServerClient.State state) {
        boolean now = state == GameServerClient.State.IN_GAME;
        if (connected.get() && !now) {
            connected.set(false);
            errorMessage.set(ErrorTexts.CONNECTION_LOST);
            addEvent(ErrorTexts.CONNECTION_LOST);
            sentInPhase = null;
            waitingForServer.set(false);
            selectedPush.set(null);
            turnEnd = null;
            if (!gameOver.get()) {
                phase.set(Phase.WAITING);
            }
            refreshTimes();
            showBoard();
            reachablePositions.clear();
            updateInput();
        }
        connected.set(now);
    }

    private void showPlayerUpdate(PlayerUpdatedMessage.Data update) {
        String name = nameOf(update.playerId());
        applyPlayerUpdate(update);
        if (update.isConnected() != null) {
            addEvent(GameEventTexts.connection(name, update.isConnected()));
        }
        if (update.isAiControlled() != null) {
            addEvent(GameEventTexts.aiMode(name, update.isAiControlled()));
        }
    }

    /**
     * Takes the connection and AI status of a player into the player list right away: the server
     * sends PLAYER_UPDATED without a new game state, for example when a connection is lost.
     * Fields missing in the message keep their value.
     */
    private void applyPlayerUpdate(PlayerUpdatedMessage.Data update) {
        PlayerColor color = colors.get(update.playerId());
        if (color == null) {
            return;
        }
        for (int i = 0; i < players.size(); i++) {
            PlayerInfo player = players.get(i);
            if (player.color() == color) {
                boolean aiControlled = update.isAiControlled() == null
                        ? player.aiControlled() : update.isAiControlled();
                boolean connected = update.isConnected() == null
                        ? player.connected() : update.isConnected();
                players.set(i, new PlayerInfo(player.name(), color, player.admin(), aiControlled,
                        connected));
                return;
            }
        }
    }

    private void showBonusEvent(Message message) {
        if (message instanceof BonusSpawnedMessage spawned) {
            addEvent(GameEventTexts.bonusSpawned(
                    GameStateMapper.bonus(spawned.data().bonusType())));
        } else if (message instanceof BonusCollectedMessage collected) {
            String id = collected.data().playerId();
            addEvent(GameEventTexts.bonusCollected(nameOf(id), isOwn(id),
                    GameStateMapper.bonus(collected.data().bonusType())));
        } else if (message instanceof BonusUsedMessage used) {
            String id = used.data().playerId();
            BonusType bonus = switch (used.data()) {
                case BonusUsedMessage.BeamData beam -> BonusType.BEAM;
                case BonusUsedMessage.SwapData swap -> BonusType.SWAP;
                case BonusUsedMessage.PushFixedData fixed -> BonusType.PUSH_FIXED;
                case BonusUsedMessage.PushTwiceData twice -> BonusType.PUSH_TWICE;
            };
            addEvent(GameEventTexts.bonusUsed(nameOf(id), isOwn(id), bonus));
        } else if (message instanceof AchievementUnlockedMessage unlocked) {
            String id = unlocked.data().playerId();
            addEvent(GameEventTexts.achievement(nameOf(id), isOwn(id),
                    unlocked.data().achievement(), unlocked.data().points()));
        }
    }

    /** Names the push or move that happened between two states of the same game. */
    private void showActions(GameStateUpdateMessage.Data before,
            GameStateUpdateMessage.Data after) {
        CurrentTurnInfo was = before.currentTurnInfo();
        String id = was.activePlayerId();
        if (was.turnState() == TurnState.WAITING_FOR_PUSH
                && id.equals(after.currentTurnInfo().activePlayerId())
                && after.currentTurnInfo().turnState() != TurnState.WAITING_FOR_PUSH
                && after.board().lastPush() != null) {
            addEvent(GameEventTexts.pushed(nameOf(id), isOwn(id),
                    GameStateMapper.push(after.board().lastPush())));
        } else if (was.turnState() != TurnState.WAITING_FOR_PUSH && isNewTurn(before, after)
                && !phaseKey(before).equals(namedMove)) {
            Position from = positionOf(before, id);
            Position to = positionOf(after, id);
            if (from == null || to == null) {
                return;
            }
            addEvent(from.equals(to) ? GameEventTexts.stayed(nameOf(id), isOwn(id))
                    : GameEventTexts.moved(nameOf(id), isOwn(id), to));
        }
    }

    /**
     * Names the move that led to a found treasure before the treasure itself: the server sends
     * {@code TREASURE_FOUND} before the state after the move, and the treasure lies on the field
     * the figure moved to (A-13).
     */
    private void nameMoveToTreasure(String playerId, int treasureId) {
        if (lastState == null || serverBoard == null
                || !playerId.equals(lastState.currentTurnInfo().activePlayerId())
                || lastState.currentTurnInfo().turnState() == TurnState.WAITING_FOR_PUSH) {
            return;
        }
        Position from = positionOf(lastState, playerId);
        Position to = null;
        Tile[][] tiles = serverBoard.tiles();
        for (int row = 0; row < tiles.length; row++) {
            for (int col = 0; col < tiles[row].length; col++) {
                Treasure treasure = tiles[row][col].treasure();
                if (treasure != null && treasure.id() == treasureId) {
                    to = new Position(row, col);
                }
            }
        }
        if (from == null || to == null) {
            return;
        }
        addEvent(from.equals(to) ? GameEventTexts.stayed(nameOf(playerId), isOwn(playerId))
                : GameEventTexts.moved(nameOf(playerId), isOwn(playerId), to));
        namedMove = phaseKey(lastState);
    }

    private static Position positionOf(GameStateUpdateMessage.Data state, String playerId) {
        return state.players().stream()
                .filter(player -> player.playerId().equals(playerId))
                .filter(player -> player.currentPosition() != null)
                .map(player -> GameStateMapper.position(player.currentPosition()))
                .findFirst()
                .orElse(null);
    }

    private void addEvent(String text) {
        events.add(text);
        if (events.size() > MAX_EVENTS) {
            events.remove(0, events.size() - MAX_EVENTS);
        }
    }

    private void showState(GameStateUpdateMessage.Data state) {
        Board current;
        try {
            current = GameStateMapper.board(state.board());
        } catch (IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot show game state: {0}", e.getMessage());
            addEvent(UNREADABLE_STATE_TEXT);
            return;
        }
        GameStateUpdateMessage.Data previous = lastState;
        lastState = state;
        CurrentTurnInfo turn = state.currentTurnInfo();
        if (previous == null || !phaseKey(previous).equals(phaseKey(state))
                || !previous.board().spareTile().equals(state.board().spareTile())) {
            selectedPush.set(null);
            spareTurns = 0;
        }
        if (sentInPhase != null && !sentInPhase.equals(phaseKey(state))) {
            sentInPhase = null;
            waitingForServer.set(false);
        }
        if (previous == null || !phaseKey(previous).equals(phaseKey(state))) {
            errorMessage.set("");
        }
        serverBoard = current;
        serverSpare = current.spareTile();
        serverSpareRotation = state.board().spareTile().rotation();
        lastPush = state.board().lastPush() == null
                ? null : GameStateMapper.push(state.board().lastPush());
        serverReachable = turn.reachablePositions().stream()
                .map(GameStateMapper::position).toList();
        blockedPush.set(lastPush == null
                ? null : new Push(lastPush.index(), lastPush.direction().opposite()));

        Map<PlayerColor, Position> figures = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, Position> homes = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, Integer> treasures = new EnumMap<>(PlayerColor.class);
        Map<PlayerColor, List<BonusType>> bonuses = new EnumMap<>(PlayerColor.class);
        List<PlayerInfo> infos = new ArrayList<>();
        PlayerColor active = null;
        for (GamePlayer player : state.players()) {
            PlayerColor color = GameStateMapper.color(player.playerColor());
            names.put(player.playerId(), player.username());
            colors.put(player.playerId(), color);
            // A player who has left has no figure on the board any more.
            if (player.currentPosition() != null) {
                figures.put(color, GameStateMapper.position(player.currentPosition()));
            }
            homes.put(color, GameStateMapper.position(player.homePosition()));
            treasures.put(color, player.remainingTreasureCount());
            bonuses.put(color, player.availableBonuses().stream()
                    .map(GameStateMapper::bonus).toList());
            infos.add(new PlayerInfo(player.username(), color, false, player.isAiControlled(),
                    player.isConnected()));
            if (player.playerId().equals(turn.activePlayerId())) {
                active = color;
            }
            if (player.playerId().equals(ownId)) {
                ownColor.set(color);
            }
        }
        serverFigures = Map.copyOf(figures);
        replace(homePositions, homes);
        replace(remainingTreasures, treasures);
        replace(bonusInventory, bonuses);
        players.setAll(infos);
        currentPlayer.set(active);
        turnEnd = gameOver.get() ? null : parseTime(turn.turnEndTime());
        refreshTimes();
        if (gameOver.get()) {
            phase.set(Phase.OVER);
            currentPlayer.set(null);
        } else if (!turn.activePlayerId().equals(ownId)) {
            phase.set(Phase.WAITING);
        } else if (turn.turnState() == TurnState.WAITING_FOR_PUSH) {
            phase.set(Phase.PUSH);
        } else if (turn.turnState() == TurnState.WAITING_FOR_MOVE) {
            phase.set(Phase.MOVE);
        } else {
            phase.set(Phase.WAITING);
        }
        showBoard();
        updateInput();

        if (previous != null) {
            showActions(previous, state);
        }
        if (previous == null || isNewTurn(previous, state)) {
            addEvent(turnText(turn.activePlayerId()));
        }
        if (turn.activePlayerId().equals(ownId)
                && turn.turnState() == TurnState.WAITING_FOR_BONUS_USE) {
            skipBonusPhase(phaseKey(state) + "|" + state.board().lastPush());
        }
    }

    /** Skips the own bonus phase with {@code PASS_MOVE}, once for each bonus phase. */
    private void skipBonusPhase(String bonusPhase) {
        if (bonusPhase.equals(skippedBonusPhase) || waitingForServer.get()) {
            return;
        }
        skippedBonusPhase = bonusPhase;
        if (client.passMove()) {
            startWaiting();
        }
    }

    /** Ends the input and shows how the game ended (F-310). */
    private void showResult(GameOverMessage.Data result) {
        List<RankingRow> rows = new ArrayList<>();
        for (RankingEntry entry : result.ranking()) {
            names.putIfAbsent(entry.playerId(), entry.username());
            rows.add(new RankingRow(entry.rank(), entry.username(), colors.get(entry.playerId()),
                    isOwn(entry.playerId()), entry.totalScore(),
                    entry.stats().treasuresCollected(), entry.stats().stepsTaken(),
                    entry.stats().tilesPushed(), entry.stats().blockedPaths(),
                    String.join(", ", entry.stats().achievements())));
        }
        ranking.setAll(rows);
        String winner = result.winnerPlayerId();
        resultText.set(GameEventTexts.result(result.reason(), nameOf(winner), isOwn(winner)));
        gameOver.set(true);
        phase.set(Phase.OVER);
        currentPlayer.set(null);
        errorMessage.set("");
        selectedPush.set(null);
        sentInPhase = null;
        waitingForServer.set(false);
        turnEnd = null;
        refreshTimes();
        showBoard();
        reachablePositions.clear();
        updateInput();
        addEvent("Spielende: " + resultText.get());
    }

    /** Shows the board of the server, or the preview of the chosen push on it. */
    private void showBoard() {
        if (serverBoard == null) {
            return;
        }
        Tile spare = shownSpareTile();
        spareTile.set(spare);
        Push push = selectedPush.get();
        if (push == null) {
            board.set(serverBoard);
            replace(figurePositions, serverFigures);
            showMoveTargets();
            return;
        }
        try {
            PushResult preview = TilePusher.pushWithPlayers(serverBoard, serverFigures, push,
                    spare.rotation(), lastPush);
            board.set(preview.board());
            replace(figurePositions, preview.playerPositions());
            showReachable(preview.board(), preview.playerPositions());
        } catch (IllegalArgumentException e) {
            LOG.log(System.Logger.Level.DEBUG, "No preview for {0}: {1}", push, e.getMessage());
            selectedPush.set(null);
            board.set(serverBoard);
            replace(figurePositions, serverFigures);
            reachablePositions.clear();
        }
    }

    /** Marks the fields of the move phase: those of the server, or those of the core. */
    private void showMoveTargets() {
        if (phase.get() != Phase.MOVE) {
            reachablePositions.clear();
        } else if (serverReachable.isEmpty()) {
            showReachable(serverBoard, serverFigures);
        } else {
            reachablePositions.retainAll(serverReachable);
            reachablePositions.addAll(serverReachable);
        }
    }

    /** Marks the fields the own figure reaches on a board; fields of other figures are not. */
    private void showReachable(Board shown, Map<PlayerColor, Position> figures) {
        Position own = ownColor.get() == null ? null : figures.get(ownColor.get());
        if (own == null) {
            reachablePositions.clear();
            return;
        }
        Set<Position> reachable = new HashSet<>(PathFinder.reachablePositions(shown, own));
        figures.forEach((color, position) -> {
            if (color != ownColor.get()) {
                reachable.remove(position);
            }
        });
        reachablePositions.retainAll(reachable);
        reachablePositions.addAll(reachable);
    }

    private Tile shownSpareTile() {
        return serverSpare.withRotation((serverSpare.rotation() + spareTurns) % 4);
    }

    private void turnSpareTile(int quarterTurns) {
        if (!canRotate.get()) {
            return;
        }
        spareTurns = (spareTurns + quarterTurns) % 4;
        showBoard();
    }

    private void startWaiting() {
        errorMessage.set("");
        sentInPhase = phaseKey(lastState);
        waitingForServer.set(true);
        updateInput();
    }

    /** Updates what the player can do and the hint, after any change of phase or choice. */
    private void updateInput() {
        boolean pushing = phase.get() == Phase.PUSH && !waitingForServer.get();
        canRotate.set(pushing);
        canPush.set(pushing && selectedPush.get() != null);
        canPass.set(phase.get() == Phase.MOVE && !waitingForServer.get());
        statusText.set(status());
    }

    private String status() {
        if (gameOver.get()) {
            return GAME_OVER_TEXT;
        }
        if (!connected.get()) {
            return ErrorTexts.CONNECTION_LOST;
        }
        if (lastState == null) {
            return WAITING_FOR_STATE_TEXT;
        }
        if (waitingForServer.get()) {
            return WAITING_FOR_SERVER_TEXT;
        }
        return switch (phase.get()) {
            case PUSH -> selectedPush.get() == null ? CHOOSE_PUSH_TEXT : CONFIRM_PUSH_TEXT;
            case MOVE -> CHOOSE_FIELD_TEXT;
            case WAITING -> turnText(lastState.currentTurnInfo().activePlayerId());
            case OVER -> GAME_OVER_TEXT;
        };
    }

    private void showSpareTile(GameStartedMessage.Data start) {
        try {
            spareTile.set(GameStateMapper.tile(start.spareTile()));
        } catch (IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot show spare tile: {0}", e.getMessage());
        }
    }

    private void showTarget(NextTreasureMessage.Data next) {
        Integer id = next.treasureId();
        if (id == null) {
            ownTarget.set(null);
            ownTargetText.set(HOME_TARGET_TEXT);
            return;
        }
        boolean known = id >= 0 && id < Treasure.NAMES.size();
        ownTarget.set(known ? Treasure.of(id) : null);
        ownTargetText.set(treasureName(id));
    }

    /**
     * Returns the name of a treasure. The server only sends the identifier, so the name comes
     * from the core.
     *
     * @param id identifier of the treasure as sent by the server
     * @return the name, or {@link #UNKNOWN_TARGET_TEXT} for an identifier outside 0 to 23
     */
    private static String treasureName(int id) {
        // Treasure.of(id) would throw an exception for an unknown identifier.
        if (id < 0 || id >= Treasure.NAMES.size()) {
            return UNKNOWN_TARGET_TEXT;
        }
        return Treasure.of(id).name();
    }

    private static String phaseKey(GameStateUpdateMessage.Data state) {
        CurrentTurnInfo turn = state.currentTurnInfo();
        return turn.activePlayerId() + "|" + turn.turnEndTime() + "|" + turn.turnState();
    }

    private static boolean isNewTurn(GameStateUpdateMessage.Data before,
            GameStateUpdateMessage.Data after) {
        return !before.currentTurnInfo().activePlayerId()
                .equals(after.currentTurnInfo().activePlayerId())
                || !before.currentTurnInfo().turnEndTime()
                        .equals(after.currentTurnInfo().turnEndTime());
    }

    private String turnText(String playerId) {
        return GameEventTexts.turn(nameOf(playerId), isOwn(playerId));
    }

    private boolean isOwn(String playerId) {
        return playerId.equals(ownId);
    }

    private String nameOf(String playerId) {
        return names.getOrDefault(playerId, "Ein Spieler");
    }

    private Instant serverNow() {
        return clock.instant().plus(client.serverClockOffset());
    }

    private static Instant parseTime(String time) {
        try {
            return time == null ? null : Instant.parse(time);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static <K, V> void replace(ObservableMap<K, V> target, Map<K, V> values) {
        target.keySet().retainAll(values.keySet());
        values.forEach((key, value) -> {
            if (!value.equals(target.get(key))) {
                target.put(key, value);
            }
        });
    }
}
