package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Coordinates;

/**
 * A server event announcing that a bonus appeared on a tile.
 * Corresponds to the message {@code BONUS_SPAWNED} in protocol standard 2.0.0.
 * @param data spawn details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BonusSpawnedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public BonusSpawnedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The spawn details.
     * Corresponds to the schema {@code BonusSpawnedData} in protocol standard 2.0.0.
     * @param bonusId opaque identifier of the bonus, for example {@code b-77}
     * @param bonusType type of the bonus
     * @param position board position of the tile carrying the bonus
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "bonusId", required = true)
        String bonusId,

        @JsonProperty(value = "bonusType", required = true)
        BonusType bonusType,

        @JsonProperty(value = "position", required = true)
        Coordinates position
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if bonusId, bonusType or position is null
         */
        public Data {
            if (bonusId == null) {
                throw new IllegalArgumentException("bonusId must not be null");
            }

            if (bonusType == null) {
                throw new IllegalArgumentException("bonusType must not be null");
            }

            if (position == null) {
                throw new IllegalArgumentException("position must not be null");
            }
        }
    }
}
