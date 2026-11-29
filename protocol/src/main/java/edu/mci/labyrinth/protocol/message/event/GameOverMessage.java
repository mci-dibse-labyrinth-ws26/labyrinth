package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.RankingEntry;

import java.util.List;
import java.util.Objects;

/**
 * A server event announcing the end of the game with the final ranking.
 * Corresponds to the message {@code GAME_OVER} in protocol standard 2.0.0.
 * @param data result of the game
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GameOverMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public GameOverMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The result of the game.
     * Corresponds to the schema {@code GameOverData} in protocol standard 2.0.0.
     * @param reason reason for the end, for example {@code HOME_REACHED_ALL_TREASURES};
     * free text because the standard defines no further values
     * @param winnerPlayerId identifier of the winner; required and not null in the standard,
     * which does not define how a game without a winner is reported
     * @param ranking final ranking of the players
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "reason", required = true)
        String reason,

        @JsonProperty(value = "winnerPlayerId", required = true)
        String winnerPlayerId,

        @JsonProperty(value = "ranking", required = true)
        List<RankingEntry> ranking
    ) {

        /**
         * Validates the required properties and defensively copies the ranking.
         * @throws IllegalArgumentException if reason or winnerPlayerId is null,
         * or ranking is null or contains null
         */
        public Data {
            if (reason == null) {
                throw new IllegalArgumentException("reason must not be null");
            }

            if (winnerPlayerId == null) {
                throw new IllegalArgumentException(
                    "winnerPlayerId must not be null"
                );
            }

            if (ranking == null || ranking.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException(
                    "ranking must not be null or contain null"
                );
            }

            ranking = List.copyOf(ranking);
        }
    }
}
