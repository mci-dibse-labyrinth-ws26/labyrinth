package edu.mci.labyrinth.client.model;

import edu.mci.labyrinth.core.PlayerColor;
import java.util.Objects;

/**
 * A player as the client shows him in the lobby and the game view (F-304, F-305).
 *
 * @param name user name of the player
 * @param color color assigned on joining (A-06)
 * @param admin whether the player may configure and start the game
 * @param aiControlled whether the AI plays for this player
 * @param connected whether the player is currently connected
 */
public record PlayerInfo(
        String name,
        PlayerColor color,
        boolean admin,
        boolean aiControlled,
        boolean connected) {

    /**
     * Validates the player.
     *
     * @throws NullPointerException if the name or color is {@code null}
     */
    public PlayerInfo {
        Objects.requireNonNull(name, "Name");
        Objects.requireNonNull(color, "Color");
    }
}
