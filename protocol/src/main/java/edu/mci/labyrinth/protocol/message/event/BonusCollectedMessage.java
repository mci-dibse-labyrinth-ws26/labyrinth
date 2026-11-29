package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.BonusType;

/**
 * A server event announcing that a player collected a bonus into the inventory.
 * Corresponds to the message {@code BONUS_COLLECTED} in protocol standard 2.0.0.
 * @param data collection details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BonusCollectedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public BonusCollectedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The collection details.
     * Corresponds to the schema {@code BonusCollectedData} in protocol standard 2.0.0.
     * @param playerId identifier of the collecting player
     * @param bonusId opaque identifier of the bonus, for example {@code b-77}
     * @param bonusType type of the bonus
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "bonusId", required = true)
        String bonusId,

        @JsonProperty(value = "bonusType", required = true)
        BonusType bonusType
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if playerId, bonusId or bonusType is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (bonusId == null) {
                throw new IllegalArgumentException("bonusId must not be null");
            }

            if (bonusType == null) {
                throw new IllegalArgumentException("bonusType must not be null");
            }
        }
    }
}
