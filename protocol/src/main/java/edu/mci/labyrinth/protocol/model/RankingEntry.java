package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One line of the final ranking.
 * Corresponds to the schema {@code RankingEntry} in protocol standard 2.0.0.
 * @param rank position in the ranking, starting at one
 * @param playerId opaque player identifier, for example {@code p-101}
 * @param username player name
 * @param totalScore total score of the player
 * @param stats key figures of the player
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RankingEntry(
    @JsonProperty(value = "rank", required = true)
    int rank,

    @JsonProperty(value = "playerId", required = true)
    String playerId,

    @JsonProperty(value = "username", required = true)
    String username,

    @JsonProperty(value = "totalScore", required = true)
    int totalScore,

    @JsonProperty(value = "stats", required = true)
    GameStats stats
) {

    /**
     * Validates the required properties.
     * @throws IllegalArgumentException if playerId, username or stats is null
     */
    public RankingEntry {
        if (playerId == null) {
            throw new IllegalArgumentException("playerId must not be null");
        }

        if (username == null) {
            throw new IllegalArgumentException("username must not be null");
        }

        if (stats == null) {
            throw new IllegalArgumentException("stats must not be null");
        }
    }
}
