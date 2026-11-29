package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A player waiting in the lobby before the game starts.
 * Corresponds to the schema {@code LobbyPlayer} in protocol standard 2.0.0.
 * @param playerId opaque player identifier, for example {@code p-101}
 * @param username player name
 * @param playerColor color assigned to the player
 * @param isAdmin whether the player may configure and start the game
 * @param isAiControlled whether the client-side AI controls the player
 * @param isConnected whether the player is currently connected
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LobbyPlayer(
    @JsonProperty(value = "playerId", required = true)
    String playerId,

    @JsonProperty(value = "username", required = true)
    String username,

    @JsonProperty(value = "playerColor", required = true)
    PlayerColor playerColor,

    @JsonProperty(value = "isAdmin", required = true)
    boolean isAdmin,

    @JsonProperty(value = "isAiControlled", required = true)
    boolean isAiControlled,

    @JsonProperty(value = "isConnected", required = true)
    boolean isConnected
) {

    /**
     * Validates the required properties.
     * @throws IllegalArgumentException if playerId, username or playerColor is null
     */
    public LobbyPlayer {
        if (playerId == null) {
            throw new IllegalArgumentException("playerId must not be null");
        }

        if (username == null) {
            throw new IllegalArgumentException("username must not be null");
        }

        if (playerColor == null) {
            throw new IllegalArgumentException("playerColor must not be null");
        }
    }
}
