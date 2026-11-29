package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.Tile;

/**
 * A server event announcing the start of the game with board size and spare tile.
 * It is not a full board snapshot; a complete {@code GAME_STATE_UPDATE} follows.
 * Corresponds to the message {@code GAME_STARTED} in protocol standard 2.0.0.
 * @param data start details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GameStartedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public GameStartedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The start details.
     * Corresponds to the schema {@code GameStartedData} in protocol standard 2.0.0.
     * @param rows number of board rows
     * @param cols number of board columns
     * @param gameEndTime end of the game as an ISO-8601 UTC timestamp ending in {@code Z},
     * kept as the exact text sent by the server
     * @param spareTile initial spare tile
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "rows", required = true)
        int rows,

        @JsonProperty(value = "cols", required = true)
        int cols,

        @JsonProperty(value = "gameEndTime", required = true)
        String gameEndTime,

        @JsonProperty(value = "spareTile", required = true)
        Tile spareTile
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if gameEndTime or spareTile is null
         */
        public Data {
            if (gameEndTime == null) {
                throw new IllegalArgumentException(
                    "gameEndTime must not be null"
                );
            }

            if (spareTile == null) {
                throw new IllegalArgumentException("spareTile must not be null");
            }
        }
    }
}
