package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * A player taking part in a running game.
 * Corresponds to the schema {@code GamePlayer} in protocol standard 4.0.0.
 * @param playerId opaque player identifier, for example {@code p-101}
 * @param username player name
 * @param playerColor color assigned to the player
 * @param currentPosition current position of the player's figure; required, null exactly
 * when the player has left, and then written as an explicit null
 * @param homePosition starting corner the player must return to
 * @param remainingTreasureCount number of treasures still to be collected
 * @param availableBonuses bonuses in the player's inventory; may be empty
 * @param isConnected whether the player is currently connected
 * @param hasLeft whether the player is permanently out of the game; such a player has no
 * figure and is not connected, but stays in the list of players
 * @param isAiControlled whether the client-side AI controls the player
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GamePlayer(
    @JsonProperty(value = "playerId", required = true)
    String playerId,

    @JsonProperty(value = "username", required = true)
    String username,

    @JsonProperty(value = "playerColor", required = true)
    PlayerColor playerColor,

    @JsonProperty(value = "currentPosition", required = true)
    Coordinates currentPosition,

    @JsonProperty(value = "homePosition", required = true)
    Coordinates homePosition,

    @JsonProperty(value = "remainingTreasureCount", required = true)
    int remainingTreasureCount,

    @JsonProperty(value = "availableBonuses", required = true)
    List<BonusType> availableBonuses,

    @JsonProperty(value = "isConnected", required = true)
    boolean isConnected,

    @JsonProperty(value = "hasLeft", required = true)
    boolean hasLeft,

    @JsonProperty(value = "isAiControlled", required = true)
    boolean isAiControlled
) {

    /**
     * Validates the required properties and defensively copies the bonus list.
     * @throws IllegalArgumentException if a required reference is null,
     * availableBonuses contains null, or hasLeft contradicts currentPosition or isConnected
     */
    public GamePlayer {
        if (playerId == null) {
            throw new IllegalArgumentException("playerId must not be null");
        }

        if (username == null) {
            throw new IllegalArgumentException("username must not be null");
        }

        if (playerColor == null) {
            throw new IllegalArgumentException("playerColor must not be null");
        }

        if (hasLeft && currentPosition != null) {
            throw new IllegalArgumentException(
                "currentPosition must be null when the player has left"
            );
        }

        if (!hasLeft && currentPosition == null) {
            throw new IllegalArgumentException(
                "currentPosition must not be null while the player is in the game"
            );
        }

        if (hasLeft && isConnected) {
            throw new IllegalArgumentException(
                "isConnected must be false when the player has left"
            );
        }

        if (homePosition == null) {
            throw new IllegalArgumentException("homePosition must not be null");
        }

        if (availableBonuses == null
            || availableBonuses.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                "availableBonuses must not be null or contain null"
            );
        }

        availableBonuses = List.copyOf(availableBonuses);
    }
}
