package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.PlayerColor;

/**
 * A server event confirming a successful connection to the sending client.
 * Corresponds to the message {@code CONNECT_ACK} in protocol standard 2.0.0.
 * @param data connection details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ConnectAckMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public ConnectAckMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The confirmed connection details.
     * Corresponds to the schema {@code ConnectAckData} in protocol standard 2.0.0.
     * @param playerId opaque identifier assigned to the player
     * @param username confirmed player name
     * @param playerColor color assigned to the player
     * @param isAdmin whether the player may configure and start the game
     * @param identifierToken session token the client keeps for reconnecting
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "username", required = true)
        String username,

        @JsonProperty(value = "playerColor", required = true)
        PlayerColor playerColor,

        @JsonProperty(value = "isAdmin", required = true)
        boolean isAdmin,

        @JsonProperty(value = "identifierToken", required = true)
        String identifierToken
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if playerId, username, playerColor
         * or identifierToken is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (username == null) {
                throw new IllegalArgumentException("username must not be null");
            }

            if (playerColor == null) {
                throw new IllegalArgumentException(
                    "playerColor must not be null"
                );
            }

            if (identifierToken == null) {
                throw new IllegalArgumentException(
                    "identifierToken must not be null"
                );
            }
        }
    }
}
