package edu.mci.labyrinth.protocol.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The parts of a player's total score.
 * Corresponds to {@code RankingEntry.scoreBreakdown} in protocol standard 4.0.0. Servers may
 * send further kinds of points as additional fields; these are ignored.
 * @param treasurePoints points for collected treasures
 * @param achievementPoints points for achievements
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ScoreBreakdown(
    @JsonProperty(value = "treasurePoints", required = true)
    int treasurePoints,

    @JsonProperty(value = "achievementPoints", required = true)
    int achievementPoints
) {
}
