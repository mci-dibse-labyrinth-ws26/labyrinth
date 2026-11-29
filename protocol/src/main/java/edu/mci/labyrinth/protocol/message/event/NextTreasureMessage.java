package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A private server event with the next secret treasure card of the receiving player.
 * After the last treasure, identifier and name are null and the player must
 * return to the home position.
 * Corresponds to the message {@code NEXT_TREASURE} in protocol standard 2.0.0.
 * @param data treasure card details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NextTreasureMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public NextTreasureMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The treasure card details.
     * Corresponds to the schema {@code NextTreasureData} in protocol standard 2.0.0.
     * @param treasureId shared treasure identifier; required, null when no treasure is left
     * and then written as an explicit null
     * @param name treasure name; required, null when no treasure is left
     * and then written as an explicit null
     * @param remainingTreasureCount cards still to be collected, including the current one
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "treasureId", required = true)
        Integer treasureId,

        @JsonProperty(value = "name", required = true)
        String name,

        @JsonProperty(value = "remainingTreasureCount", required = true)
        int remainingTreasureCount
    ) {
    }
}
