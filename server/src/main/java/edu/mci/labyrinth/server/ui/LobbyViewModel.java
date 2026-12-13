package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.server.GameServer;
import edu.mci.labyrinth.server.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * State and logic of the lobby view: the players, the start button and a status line
 * (F-205, F-206).
 *
 * <p>The window calls {@link #update(List, boolean)} on the JavaFX thread whenever the lobby
 * changes. The view model needs no window and is tested on its own.
 */
public final class LobbyViewModel {

    private final ObservableList<LobbyRow> players = FXCollections.observableArrayList();
    private final ReadOnlyBooleanWrapper canStart = new ReadOnlyBooleanWrapper(false);
    private final ReadOnlyStringWrapper status = new ReadOnlyStringWrapper("");
    /** Shown in the status line when the server rejects the start of a game. */
    static final String START_REJECTED_TEXT =
            "Spielstart abgelehnt, den Grund zeigt das Protokoll";

    /**
     * Starts the game and tells whether it worked. A {@link BooleanSupplier} is a function
     * without parameters that returns a {@code boolean}, comparable to {@code Func<bool>} in C#.
     */
    private final BooleanSupplier startAction;

    /**
     * Creates the view model.
     *
     * @param startAction starts the game and returns {@code true} on success, for example
     *     {@link GameServer#startGame()}
     */
    public LobbyViewModel(BooleanSupplier startAction) {
        this.startAction = Objects.requireNonNull(startAction, "Start action must not be null");
        update(List.of(), false);
    }

    /**
     * Shows a new state of the lobby.
     *
     * @param members the players in join order; the first one is the admin (A-35)
     * @param gameRunning whether a game is running
     */
    public void update(List<LobbyMember> members, boolean gameRunning) {
        List<LobbyRow> rows = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            LobbyMember member = members.get(i);
            // Players leave the lobby when they disconnect; AI mode follows with SET_AI_MODE.
            rows.add(new LobbyRow(member.username(), member.color(), i == 0, false, true));
        }
        players.setAll(rows);
        canStart.set(GameServer.canStart(members.size(), gameRunning));
        status.set(statusText(members.size(), gameRunning));
    }

    /**
     * Returns the players shown in the table.
     *
     * @return the players in join order
     */
    public ObservableList<LobbyRow> players() {
        return players;
    }

    /**
     * Returns whether the start button is enabled (F-206).
     *
     * @return {@code true} with at least two players and no running game
     */
    public ReadOnlyBooleanProperty canStartProperty() {
        return canStart.getReadOnlyProperty();
    }

    /**
     * Returns the status line below the lobby.
     *
     * @return a short German description of the lobby state
     */
    public ReadOnlyStringProperty statusProperty() {
        return status.getReadOnlyProperty();
    }

    /**
     * Starts the game if the start condition holds (F-206).
     *
     * <p>The server checks the start again. If it rejects the start, the status line shows a
     * message; the reason is written as a warning into the game log.
     *
     * @return {@code true} if the game was started
     */
    public boolean startGame() {
        if (!canStart.get()) {
            return false;
        }
        boolean started = startAction.getAsBoolean();
        if (!started) {
            status.set(START_REJECTED_TEXT);
        }
        return started;
    }

    private static String statusText(int playerCount, boolean gameRunning) {
        if (gameRunning) {
            return "Partie läuft";
        }
        if (playerCount < GameConfig.MIN_PLAYERS) {
            return "Warte auf Spieler (" + playerCount + " von mindestens "
                    + GameConfig.MIN_PLAYERS + ")";
        }
        return playerCount + " Spieler bereit";
    }
}
