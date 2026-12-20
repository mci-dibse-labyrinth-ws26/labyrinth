package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.client.net.GameServerClient.State;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.InvalidConfigException;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;

/**
 * View model of the lobby: players with color, admin, AI and connection status, and for the
 * admin the game configuration and the start of the game (F-304, UC-04, UC-05).
 *
 * <p>The players come from the game server ({@code LOBBY_STATE}, {@code PLAYER_UPDATED}), so
 * the admin role can move to the own player while the lobby is open (A-35). Starting sends
 * {@code START_GAME}; the game view opens for every player once the server announces
 * {@code GAME_STARTED}. Rejections and a lost connection are shown as messages (F-308).
 */
public final class LobbyViewModel {

    /** Treasures per player used until the admin chooses another number (Pflichtenheft 6.6). */
    public static final int DEFAULT_TREASURES_PER_PLAYER = 6;

    /** Bonus interval in rounds used until the admin chooses another one (Pflichtenheft 6.6). */
    public static final int DEFAULT_BONUS_SPAWN_INTERVAL = 3;

    /**
     * Remaining time from which a game counts as unlimited: the standard sends start plus
     * 24 hours for a game without time limit; one minute allows for the delay of the message.
     */
    static final Duration UNLIMITED_GAME = Duration.ofHours(24).minusMinutes(1);

    /** Shown when the configuration is rejected before it is sent. */
    static final String INVALID_CONFIG_TEXT = "Diese Konfiguration ist nicht zulässig. Bitte "
            + "Spielfeldgröße und Schätze je Spieler prüfen.";

    private final Navigator navigator;
    private final ClientSession session;
    private final GameServerClient client;
    private final BiFunction<GameConfig, List<PlayerColor>, GameSetup> gameFactory;

    private final ObservableList<PlayerInfo> players = FXCollections.observableArrayList();
    private final ReadOnlyObjectWrapper<PlayerInfo> ownPlayer = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyBooleanWrapper admin = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper waitingForStart = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canStart = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper connected = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper errorMessage = new ReadOnlyStringWrapper("");

    private final IntegerProperty rows = new SimpleIntegerProperty(Board.DEFAULT_SIZE);
    private final IntegerProperty cols = new SimpleIntegerProperty(Board.DEFAULT_SIZE);
    private final IntegerProperty maxPlayers = new SimpleIntegerProperty(GameConfig.MAX_PLAYERS);
    private final IntegerProperty treasuresPerPlayer =
            new SimpleIntegerProperty(DEFAULT_TREASURES_PER_PLAYER);
    private final IntegerProperty gameDurationMinutes =
            new SimpleIntegerProperty(ClientSession.DEFAULT_GAME_DURATION_SECONDS / 60);
    private final IntegerProperty bonusSpawnInterval =
            new SimpleIntegerProperty(DEFAULT_BONUS_SPAWN_INTERVAL);

    private final ListChangeListener<LobbyPlayer> lobbyListener = change -> showPlayers();
    private final ChangeListener<State> stateListener = (obs, old, state) -> onStateChanged(state);
    private final ChangeListener<String> errorListener = (obs, old, text) -> onError(text);

    /**
     * Creates the view model and shows the players the server reported so far.
     *
     * @param navigator navigation between the screens
     * @param session shared state; receives players, own color, game and game duration
     * @param client connection to the game server with the lobby state
     * @param gameFactory creates the starting state shown in the game view; for now test data,
     *     until the game view follows the state of the server
     */
    public LobbyViewModel(Navigator navigator, ClientSession session, GameServerClient client,
            BiFunction<GameConfig, List<PlayerColor>, GameSetup> gameFactory) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.client = Objects.requireNonNull(client, "Client");
        this.gameFactory = Objects.requireNonNull(gameFactory, "Game factory");

        showPlayers();
        connected.set(isConnected(client.stateProperty().get()));
        errorMessage.set(client.errorMessageProperty().get());
        canStart.bind(admin.getReadOnlyProperty()
                .and(client.canStartProperty())
                .and(client.stateProperty().isEqualTo(State.IN_LOBBY))
                .and(waitingForStart.not())
                .and(Bindings.size(players).greaterThanOrEqualTo(GameConfig.MIN_PLAYERS)));

        client.lobbyPlayers().addListener(lobbyListener);
        client.stateProperty().addListener(stateListener);
        client.errorMessageProperty().addListener(errorListener);
    }

    /**
     * Returns the players of the lobby in join order.
     *
     * @return observable list of players
     */
    public ObservableList<PlayerInfo> players() {
        return players;
    }

    /**
     * Returns the own player.
     *
     * @return read-only property of the own player, {@code null} if the player is not in the
     *     lobby
     */
    public ReadOnlyObjectProperty<PlayerInfo> ownPlayerProperty() {
        return ownPlayer.getReadOnlyProperty();
    }

    /**
     * Returns whether the own player is admin and therefore sees the configuration (F-304).
     *
     * @return read-only property, {@code true} for the admin
     */
    public ReadOnlyBooleanProperty adminProperty() {
        return admin.getReadOnlyProperty();
    }

    /**
     * Returns whether the game can be started: the own player is admin, at least two players
     * are in the lobby and the server allows the start (V-13, V-14).
     *
     * @return read-only property, {@code true} if {@link #startGame()} is possible
     */
    public ReadOnlyBooleanProperty canStartProperty() {
        return canStart.getReadOnlyProperty();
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
     * Returns the message of the last failed start or of a lost connection (F-308).
     *
     * @return read-only property of the German message, empty without error
     */
    public ReadOnlyStringProperty errorMessageProperty() {
        return errorMessage.getReadOnlyProperty();
    }

    /**
     * Returns the number of rows of the board (A-01).
     *
     * @return property of the rows, odd and between 3 and 15
     */
    public IntegerProperty rowsProperty() {
        return rows;
    }

    /**
     * Returns the number of columns of the board (A-01).
     *
     * @return property of the columns, odd and between 3 and 15
     */
    public IntegerProperty colsProperty() {
        return cols;
    }

    /**
     * Returns the largest number of players.
     *
     * @return property of the maximum number of players, 2 to 4
     */
    public IntegerProperty maxPlayersProperty() {
        return maxPlayers;
    }

    /**
     * Returns the number of treasures each player has to find (A-04).
     *
     * @return property of the treasures per player
     */
    public IntegerProperty treasuresPerPlayerProperty() {
        return treasuresPerPlayer;
    }

    /**
     * Returns the game duration in minutes; 0 means unlimited (Pflichtenheft 6.6).
     *
     * @return property of the game duration
     */
    public IntegerProperty gameDurationMinutesProperty() {
        return gameDurationMinutes;
    }

    /**
     * Returns the number of rounds between two new bonuses; 0 means no bonuses (A-16).
     *
     * @return property of the bonus interval
     */
    public IntegerProperty bonusSpawnIntervalProperty() {
        return bonusSpawnInterval;
    }

    /**
     * Asks the server to start the game with the current configuration ({@code START_GAME}).
     * Without the right to start nothing happens; a configuration the core already rejects
     * sets {@link #errorMessageProperty()} and is not sent. The game view opens with
     * {@code GAME_STARTED}.
     */
    public void startGame() {
        if (!canStart.get()) {
            return;
        }
        try {
            new GameConfig(rows.get(), cols.get(), players.size(), treasuresPerPlayer.get());
        } catch (InvalidConfigException e) {
            errorMessage.set(INVALID_CONFIG_TEXT);
            return;
        }
        errorMessage.set("");
        StartGameMessage.Data settings = new StartGameMessage.Data(
                new StartGameMessage.BoardSize(rows.get(), cols.get()),
                maxPlayers.get(),
                treasuresPerPlayer.get(),
                gameDurationMinutes.get() * 60,
                null,
                bonusSpawnInterval.get());
        if (client.startGame(settings)) {
            waitingForStart.set(true);
        }
    }

    /**
     * Leaves the lobby with {@code DISCONNECT} and returns to the server selection.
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
        client.lobbyPlayers().removeListener(lobbyListener);
        client.stateProperty().removeListener(stateListener);
        client.errorMessageProperty().removeListener(errorListener);
        canStart.unbind();
        canStart.set(false);
    }

    /**
     * Returns the seconds from now until the end of the game sent with {@code GAME_STARTED}.
     *
     * <p>An unlimited game has no end, but {@code gameEndTime} is required: the standard sends
     * the start plus 24 hours, our server a time far in the future. Both count as unlimited, so
     * every end at least {@link #UNLIMITED_GAME} away gives {@code 0}.
     *
     * @param gameEndTime end of the game as UTC time stamp in ISO 8601
     * @param now the current time
     * @return remaining seconds of the game, or {@code 0} for an unlimited game and for a time
     *     stamp that is invalid or not in the future
     */
    static int secondsUntil(String gameEndTime, Instant now) {
        try {
            Duration left = Duration.between(now, Instant.parse(gameEndTime));
            if (left.isNegative() || left.compareTo(UNLIMITED_GAME) >= 0) {
                return 0;
            }
            return (int) left.toSeconds();
        } catch (DateTimeParseException | NullPointerException e) {
            // Shown as unlimited; the time is only shown, the server watches it (F-223).
            return 0;
        }
    }

    private void showPlayers() {
        String ownId = client.ownPlayerId();
        List<PlayerInfo> infos = new ArrayList<>();
        PlayerInfo own = null;
        for (LobbyPlayer player : client.lobbyPlayers()) {
            PlayerInfo info = new PlayerInfo(player.username(),
                    PlayerColor.valueOf(player.playerColor().name()),
                    player.isAdmin(), player.isAiControlled(), player.isConnected());
            infos.add(info);
            if (player.playerId().equals(ownId)) {
                own = info;
            }
        }
        players.setAll(infos);
        ownPlayer.set(own);
        admin.set(own != null && own.admin());
        session.players().setAll(infos);
        session.ownColorProperty().set(own == null ? null : own.color());
    }

    private void onStateChanged(State state) {
        connected.set(isConnected(state));
        if (state == State.IN_GAME) {
            waitingForStart.set(false);
            openGame(client.gameStartProperty().get());
        } else if (state != State.IN_LOBBY) {
            waitingForStart.set(false);
        }
    }

    private static boolean isConnected(State state) {
        return state == State.IN_LOBBY || state == State.IN_GAME;
    }

    private void onError(String text) {
        if (!text.isEmpty()) {
            waitingForStart.set(false);
        }
        errorMessage.set(text);
    }

    private void openGame(GameStartedMessage.Data start) {
        List<PlayerColor> colors = players.stream().map(PlayerInfo::color).toList();
        GameConfig config = placeholderConfig(start.rows(), start.cols(), colors.size(),
                treasuresPerPlayer.get());
        if (config == null) {
            errorMessage.set("Die Partie hat begonnen, die Spielansicht kann sie aber nicht "
                    + "darstellen.");
            return;
        }
        session.gameSetupProperty().set(gameFactory.apply(config, colors));
        session.gameDurationSecondsProperty().set(
                secondsUntil(start.gameEndTime(), Instant.now()));
        navigator.goTo(Screen.GAME);
    }

    /**
     * Returns the configuration of the placeholder game shown until the game view follows the
     * server (AIP6-39).
     *
     * <p>Board size and players come from the server. The number of treasures does not:
     * {@code GAME_STARTED} does not carry it, and players other than the admin only know their
     * local default. Starting from the given number, the largest number of treasures per player
     * that fits the board is used, so every board the server accepts can be shown. The admin
     * keeps the number they sent, because it was checked before sending.
     *
     * @param rows rows of the board from {@code GAME_STARTED}
     * @param cols columns of the board from {@code GAME_STARTED}
     * @param playerCount number of players in the lobby
     * @param preferredTreasures treasures per player to use if they fit the board
     * @return a valid configuration, or {@code null} if no number of treasures makes board and
     *     players valid
     */
    static GameConfig placeholderConfig(int rows, int cols, int playerCount,
            int preferredTreasures) {
        for (int treasures = Math.max(preferredTreasures, 1); treasures >= 1; treasures--) {
            try {
                return new GameConfig(rows, cols, playerCount, treasures);
            } catch (InvalidConfigException e) {
                // Too many treasures for this board, or board and players are invalid anyway.
            }
        }
        return null;
    }
}
