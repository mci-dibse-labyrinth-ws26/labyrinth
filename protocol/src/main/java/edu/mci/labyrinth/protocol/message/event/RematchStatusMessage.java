package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

import java.util.List;
import java.util.Objects;

/**
 * A server event with the rematch commitments and whether the lobby is open again.
 * Corresponds to the message {@code REMATCH_STATUS} in protocol standard 2.0.0.
 * @param data rematch status
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RematchStatusMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public RematchStatusMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The rematch status.
     * Corresponds to the schema {@code RematchStatusData} in protocol standard 2.0.0.
     * @param readyPlayerIds identifiers of the players ready for a rematch; may be empty
     * @param timeoutSecondsRemaining seconds left in the priority window of the previous players
     * @param isOpenForNewPlayers whether new players may join the lobby
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "readyPlayerIds", required = true)
        List<String> readyPlayerIds,

        @JsonProperty(value = "timeoutSecondsRemaining", required = true)
        int timeoutSecondsRemaining,

        @JsonProperty(value = "isOpenForNewPlayers", required = true)
        boolean isOpenForNewPlayers
    ) {

        /**
         * Validates and defensively copies the player identifiers.
         * @throws IllegalArgumentException if readyPlayerIds is null or contains null
         */
        public Data {
            if (readyPlayerIds == null
                || readyPlayerIds.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException(
                    "readyPlayerIds must not be null or contain null"
                );
            }

            readyPlayerIds = List.copyOf(readyPlayerIds);
        }
    }
}
