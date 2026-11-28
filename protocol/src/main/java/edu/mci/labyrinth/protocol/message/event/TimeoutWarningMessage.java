package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event announcing a timeout countdown for an inactive player.
 * Corresponds to the message {@code TIMEOUT_WARNING} in protocol standard 2.0.0.
 * @param data countdown details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TimeoutWarningMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public TimeoutWarningMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The countdown details.
     * Corresponds to the schema {@code TimeoutWarningData} in protocol standard 2.0.0.
     * @param playerId identifier of the inactive player
     * @param countdownSeconds seconds left before the timeout
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "countdownSeconds", required = true)
        int countdownSeconds
    ) {

        /**
         * Validates the required player identifier.
         * @throws IllegalArgumentException if playerId is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }
        }
    }
}
