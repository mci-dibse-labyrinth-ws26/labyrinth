package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event announcing that a player found the current treasure.
 * Corresponds to the message {@code TREASURE_FOUND} in protocol standard 2.0.0.
 * @param data find details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TreasureFoundMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public TreasureFoundMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The find details.
     * Corresponds to the schema {@code TreasureFoundData} in protocol standard 2.0.0.
     * @param playerId identifier of the player who found the treasure
     * @param treasureId shared identifier of the found treasure
     * @param treasureName name of the found treasure
     * @param pointsAwarded points awarded; no binding point system is defined
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "treasureId", required = true)
        int treasureId,

        @JsonProperty(value = "treasureName", required = true)
        String treasureName,

        @JsonProperty(value = "pointsAwarded", required = true)
        int pointsAwarded
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if playerId or treasureName is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (treasureName == null) {
                throw new IllegalArgumentException(
                    "treasureName must not be null"
                );
            }
        }
    }
}
