package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.core.PlayerColor;
import java.util.Objects;

/**
 * A player who has joined the lobby (F-204).
 *
 * @param playerId opaque identifier of the player, sent with {@code CONNECT_ACK}
 * @param username the confirmed username
 * @param color color assigned on joining (A-06)
 * @param identifierToken secret token the client keeps for reconnecting
 */
public record LobbyMember(
        String playerId, String username, PlayerColor color, String identifierToken) {

    /**
     * Checks that no part is missing.
     *
     * @throws NullPointerException if a part is null
     */
    public LobbyMember {
        Objects.requireNonNull(playerId, "Player id must not be null");
        Objects.requireNonNull(username, "Username must not be null");
        Objects.requireNonNull(color, "Color must not be null");
        Objects.requireNonNull(identifierToken, "Identifier token must not be null");
    }
}
