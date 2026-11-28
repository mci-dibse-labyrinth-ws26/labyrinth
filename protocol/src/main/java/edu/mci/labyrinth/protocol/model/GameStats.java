package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * Key figures of one player at the end of a game.
 * Corresponds to the schema {@code GameStats} in protocol standard 2.0.0.
 * @param stepsTaken number of fields the player moved across
 * @param tilesPushed number of pushes performed by the player
 * @param treasuresCollected number of treasures the player collected
 * @param blockedPaths number of paths the player blocked
 * @param achievements names of the unlocked achievements; server-specific free text, may be empty
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GameStats(
    @JsonProperty(value = "stepsTaken", required = true)
    int stepsTaken,

    @JsonProperty(value = "tilesPushed", required = true)
    int tilesPushed,

    @JsonProperty(value = "treasuresCollected", required = true)
    int treasuresCollected,

    @JsonProperty(value = "blockedPaths", required = true)
    int blockedPaths,

    @JsonProperty(value = "achievements", required = true)
    List<String> achievements
) {

    /**
     * Validates and defensively copies the achievement names.
     * @throws IllegalArgumentException if achievements is null or contains null
     */
    public GameStats {
        if (achievements == null
            || achievements.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                "achievements must not be null or contain null"
            );
        }

        achievements = List.copyOf(achievements);
    }
}
