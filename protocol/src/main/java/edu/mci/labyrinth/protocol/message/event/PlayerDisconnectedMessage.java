package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event announcing that a player has left or was removed.
 * Corresponds to the message {@code PLAYER_DISCONNECTED} in protocol standard 2.0.0.
 * @param data disconnection details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlayerDisconnectedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public PlayerDisconnectedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The disconnection details.
     * Corresponds to the schema {@code PlayerDisconnectedData} in protocol standard 2.0.0.
     * @param playerId identifier of the removed player
     * @param reason reason for the removal, for example {@code TIMEOUT};
     * free text because the standard defines no complete list
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "reason", required = true)
        String reason
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if playerId or reason is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (reason == null) {
                throw new IllegalArgumentException("reason must not be null");
            }
        }
    }
}
