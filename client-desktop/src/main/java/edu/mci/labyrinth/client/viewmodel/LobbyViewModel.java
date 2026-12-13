package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.InvalidConfigException;
import edu.mci.labyrinth.core.PlayerColor;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * View model of the lobby: players with color, admin, AI and connection status, and for the
 * admin the game configuration and the start of the game (F-304).
 */
public final class LobbyViewModel {

    /** Treasures per player used until the admin chooses another number (Pflichtenheft 6.6). */
    public static final int DEFAULT_TREASURES_PER_PLAYER = 6;

    /** Bonus interval in rounds used until the admin chooses another one (Pflichtenheft 6.6). */
    public static final int DEFAULT_BONUS_SPAWN_INTERVAL = 3;

    private final Navigator navigator;
    private final ClientSession session;
    private final BiFunction<GameConfig, List<PlayerColor>, GameSetup> gameFactory;

    private final ObservableList<PlayerInfo> players = FXCollections.observableArrayList();
    private final ReadOnlyObjectWrapper<PlayerInfo> ownPlayer = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyBooleanWrapper admin = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canStart = new ReadOnlyBooleanWrapper();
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

    /**
     * Creates the view model and loads the players of the lobby.
     *
     * @param navigator navigation between the screens
     * @param session shared state with the own user name; receives players, own color and game
     * @param playerSource delivers the lobby players for the own user name; for now test data
     * @param gameFactory creates the starting state of a game; for now test data
     */
    public LobbyViewModel(Navigator navigator, ClientSession session,
            Function<String, List<PlayerInfo>> playerSource,
            BiFunction<GameConfig, List<PlayerColor>, GameSetup> gameFactory) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.gameFactory = Objects.requireNonNull(gameFactory, "Game factory");
        Objects.requireNonNull(playerSource, "Player source");

        String ownName = session.usernameProperty().get();
        players.setAll(playerSource.apply(ownName));
        ownPlayer.set(players.stream()
                .filter(player -> player.name().equals(ownName))
                .findFirst()
                .orElse(null));
        admin.set(ownPlayer.get() != null && ownPlayer.get().admin());
        canStart.bind(admin.getReadOnlyProperty()
                .and(Bindings.size(players).greaterThanOrEqualTo(GameConfig.MIN_PLAYERS)));

        session.players().setAll(players);
        session.ownColorProperty().set(ownPlayer.get() == null ? null : ownPlayer.get().color());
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
     * @return read-only property of the own player, {@code null} if the name is not in the lobby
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
     * Returns whether the game can be started: the own player is admin and at least two players
     * are in the lobby (V-13, V-14).
     *
     * @return read-only property, {@code true} if {@link #startGame()} is possible
     */
    public ReadOnlyBooleanProperty canStartProperty() {
        return canStart.getReadOnlyProperty();
    }

    /**
     * Returns the message of the last failed start.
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
     * Starts the game with the current configuration and opens the game view. Without the right
     * to start nothing happens; an invalid configuration sets {@link #errorMessageProperty()}.
     */
    public void startGame() {
        if (!canStart.get()) {
            return;
        }
        List<PlayerColor> colors = players.stream().map(PlayerInfo::color).toList();
        try {
            GameConfig config = new GameConfig(rows.get(), cols.get(), colors.size(),
                    treasuresPerPlayer.get());
            session.gameSetupProperty().set(gameFactory.apply(config, colors));
        } catch (InvalidConfigException e) {
            errorMessage.set("Diese Konfiguration ist nicht zulässig. Bitte Spielfeldgröße und "
                    + "Schätze je Spieler prüfen.");
            return;
        }
        errorMessage.set("");
        session.gameDurationSecondsProperty().set(gameDurationMinutes.get() * 60);
        navigator.goTo(Screen.GAME);
    }

    /**
     * Leaves the lobby and returns to the server selection.
     */
    public void leave() {
        session.players().clear();
        session.ownColorProperty().set(null);
        navigator.resetTo(Screen.CONNECTION);
    }
}
