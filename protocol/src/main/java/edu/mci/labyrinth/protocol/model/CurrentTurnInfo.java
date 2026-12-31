package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * The active player, the current turn phase and the turn deadline.
 * @param activePlayerId identifier of the player whose turn it is
 * @param turnState current phase of the turn
 * @param turnEndTime end of the turn as an ISO-8601 UTC timestamp ending in {@code Z},
 * kept as the exact text sent by the server
 * @param reachablePositions positions the active player can move to; may be empty
 * @param activeBonus bonus activated in this turn; required, null without a bonus
 * and then written as an explicit null
 * @param remainingPushes pushes still to be made in this turn, from 0 to 2;
 * 2 only after activating {@code PUSH_TWICE}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CurrentTurnInfo(
    @JsonProperty(value = "activePlayerId", required = true)
    String activePlayerId,

    @JsonProperty(value = "turnState", required = true)
    TurnState turnState,

    @JsonProperty(value = "turnEndTime", required = true)
    String turnEndTime,

    @JsonProperty(value = "reachablePositions", required = true)
    List<Coordinates> reachablePositions,

    @JsonProperty(value = "activeBonus", required = true)
    BonusType activeBonus,

    @JsonProperty(value = "remainingPushes", required = true)
    int remainingPushes
) {

    /**
     * Validates the required properties and defensively copies the positions.
     * @throws IllegalArgumentException if activePlayerId, turnState, turnEndTime
     * or reachablePositions is null, or reachablePositions contains null
     */
    public CurrentTurnInfo {
        if (activePlayerId == null) {
            throw new IllegalArgumentException(
                "activePlayerId must not be null"
            );
        }

        if (turnState == null) {
            throw new IllegalArgumentException("turnState must not be null");
        }

        if (turnEndTime == null) {
            throw new IllegalArgumentException("turnEndTime must not be null");
        }

        if (reachablePositions == null
            || reachablePositions.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                "reachablePositions must not be null or contain null"
            );
        }

        reachablePositions = List.copyOf(reachablePositions);
    }
}
