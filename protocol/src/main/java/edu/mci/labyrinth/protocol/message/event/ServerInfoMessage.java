package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event sent right after the WebSocket handshake to signal readiness.
 * Corresponds to the message {@code SERVER_INFO} in protocol standard 2.0.0.
 * @param data server information
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ServerInfoMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public ServerInfoMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The server information.
     * Corresponds to the schema {@code ServerInfoData} in protocol standard 2.0.0.
     * @param serverVersion version of the server software; informational only
     * @param serverTime current server time as an ISO-8601 UTC timestamp ending in {@code Z},
     * kept as the exact text sent by the server
     * @param motd message of the day
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "serverVersion", required = true)
        String serverVersion,

        @JsonProperty(value = "serverTime", required = true)
        String serverTime,

        @JsonProperty(value = "motd", required = true)
        String motd
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if serverVersion, serverTime or motd is null
         */
        public Data {
            if (serverVersion == null) {
                throw new IllegalArgumentException(
                    "serverVersion must not be null"
                );
            }

            if (serverTime == null) {
                throw new IllegalArgumentException("serverTime must not be null");
            }

            if (motd == null) {
                throw new IllegalArgumentException("motd must not be null");
            }
        }
    }
}
