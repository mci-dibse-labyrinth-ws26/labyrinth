package edu.mci.labyrinth.client.model;

import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * State the screens of the client share: directory address, chosen server, own name and color,
 * the players and the running game.
 *
 * <p>One view model writes a value, the view model of the next screen reads it. Players and
 * own color come from the game server; the game itself is still test data until the game view
 * follows the server.
 */
public final class ClientSession {

    /** Game duration used until the admin chooses another one (Pflichtenheft 6.6). */
    public static final int DEFAULT_GAME_DURATION_SECONDS = 1800;

    private final StringProperty directoryUrl = new SimpleStringProperty("");
    private final ObjectProperty<ServerEntry> server = new SimpleObjectProperty<>();
    private final StringProperty username = new SimpleStringProperty("");
    private final ObjectProperty<PlayerColor> ownColor = new SimpleObjectProperty<>();
    private final ObservableList<PlayerInfo> players = FXCollections.observableArrayList();
    private final ObjectProperty<GameSetup> gameSetup = new SimpleObjectProperty<>();
    private final IntegerProperty gameDurationSeconds =
            new SimpleIntegerProperty(DEFAULT_GAME_DURATION_SECONDS);

    /**
     * Creates an empty session without server, name or game.
     */
    public ClientSession() {
    }

    /**
     * Returns the address of the directory the server list was last loaded from (F-105).
     *
     * @return property of the address, empty until set
     */
    public StringProperty directoryUrlProperty() {
        return directoryUrl;
    }

    /**
     * Returns the server the player chose.
     *
     * @return property of the chosen server, {@code null} before a choice
     */
    public ObjectProperty<ServerEntry> serverProperty() {
        return server;
    }

    /**
     * Returns the user name of the own player.
     *
     * @return property of the user name, empty before the login
     */
    public StringProperty usernameProperty() {
        return username;
    }

    /**
     * Returns the color of the own player (A-06).
     *
     * @return property of the own color, {@code null} before joining the lobby
     */
    public ObjectProperty<PlayerColor> ownColorProperty() {
        return ownColor;
    }

    /**
     * Returns all players of the lobby or game, the own player included.
     *
     * @return modifiable list of players
     */
    public ObservableList<PlayerInfo> players() {
        return players;
    }

    /**
     * Returns the starting state of the running game.
     *
     * @return property of the game setup, {@code null} while no game runs
     */
    public ObjectProperty<GameSetup> gameSetupProperty() {
        return gameSetup;
    }

    /**
     * Returns the configured game duration; 0 means unlimited (Pflichtenheft 6.6).
     *
     * @return property of the game duration in seconds
     */
    public IntegerProperty gameDurationSecondsProperty() {
        return gameDurationSeconds;
    }
}
