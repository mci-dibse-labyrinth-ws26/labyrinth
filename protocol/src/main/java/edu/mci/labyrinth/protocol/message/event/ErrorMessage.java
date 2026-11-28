package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.ErrorCode;

/**
 * A server event rejecting a command of the receiving client.
 * Corresponds to the message {@code ERROR} in protocol standard 2.0.0.
 * @param data error details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ErrorMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public ErrorMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The error details.
     * Corresponds to the schema {@code ErrorData} in protocol standard 2.0.0.
     * @param errorCode standardized error code
     * @param correlationType type of the rejected command, which may also be an unknown type;
     * identifies the command type only, not a single request
     * @param message human-readable description; optional, null when absent and then omitted
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "errorCode", required = true)
        ErrorCode errorCode,

        @JsonProperty(value = "correlationType", required = true)
        String correlationType,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        String message
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if errorCode or correlationType is null
         */
        public Data {
            if (errorCode == null) {
                throw new IllegalArgumentException("errorCode must not be null");
            }

            if (correlationType == null) {
                throw new IllegalArgumentException(
                    "correlationType must not be null"
                );
            }
        }
    }
}
