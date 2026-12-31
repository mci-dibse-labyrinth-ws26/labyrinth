package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;

/**
 * A server event announcing that a player has permanently left or was removed.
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
     * @param playerId identifier of the removed player
     * @param reason reason for the removal
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "reason", required = true)
        PlayerDisconnectedReason reason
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
