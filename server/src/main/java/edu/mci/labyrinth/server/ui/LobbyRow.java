package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.core.PlayerColor;
import java.util.Objects;

/**
 * One player in the lobby table of the server window (F-205).
 *
 * @param username name of the player
 * @param color color of the player
 * @param admin whether the player is the admin (A-35)
 * @param aiControlled whether the client-side AI controls the player
 * @param connected whether the player is connected
 */
public record LobbyRow(String username, PlayerColor color, boolean admin, boolean aiControlled,
        boolean connected) {

    /**
     * Checks that no part is missing.
     *
     * @throws NullPointerException if the name or the color is null
     */
    public LobbyRow {
        Objects.requireNonNull(username, "Username must not be null");
        Objects.requireNonNull(color, "Color must not be null");
    }
}
