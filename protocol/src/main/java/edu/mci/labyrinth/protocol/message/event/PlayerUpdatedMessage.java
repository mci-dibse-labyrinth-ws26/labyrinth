package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event with a partial status change of one player.
 * Corresponds to the message {@code PLAYER_UPDATED} in protocol standard 2.0.0.
 * @param data changed player status
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlayerUpdatedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public PlayerUpdatedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The changed player status; only the changed flags are present.
     * Corresponds to the schema {@code PlayerUpdatedData} in protocol standard 2.0.0.
     * @param playerId identifier of the changed player
     * @param isAiControlled whether the client-side AI controls the player;
     * optional, null when unchanged and then omitted
     * @param isConnected whether the player is connected;
     * optional, null when unchanged and then omitted
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty("isAiControlled")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        Boolean isAiControlled,

        @JsonProperty("isConnected")
        @JsonInclude(JsonInclude.Include.NON_NULL)
        Boolean isConnected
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
