package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The complete settings of a game; all six properties are required.
 *
 * <p>The value ranges are not checked here, because the server answers invalid values with
 * {@code INVALID_CONFIG}.
 * @param boardSize board dimensions
 * @param maxPlayers player limit; between 2 and 4
 * @param treasureCardCount treasures per player; multiplied by maxPlayers at most 24
 * @param gameDurationInSeconds game duration; 0 for unlimited
 * @param turnTimeoutInSeconds time limit per turn
 * @param bonusSpawnInterval rounds between two bonuses
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GameSettings(
    @JsonProperty(value = "boardSize", required = true)
    BoardSize boardSize,

    @JsonProperty(value = "maxPlayers", required = true)
    int maxPlayers,

    @JsonProperty(value = "treasureCardCount", required = true)
    int treasureCardCount,

    @JsonProperty(value = "gameDurationInSeconds", required = true)
    int gameDurationInSeconds,

    @JsonProperty(value = "turnTimeoutInSeconds", required = true)
    int turnTimeoutInSeconds,

    @JsonProperty(value = "bonusSpawnInterval", required = true)
    int bonusSpawnInterval
) {

    /**
     * Validates the required board size.
     * @throws IllegalArgumentException if boardSize is null
     */
    public GameSettings {
        if (boardSize == null) {
            throw new IllegalArgumentException("boardSize must not be null");
        }
    }
}
