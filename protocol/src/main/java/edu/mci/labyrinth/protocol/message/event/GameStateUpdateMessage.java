package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.Board;
import edu.mci.labyrinth.protocol.model.CurrentTurnInfo;
import edu.mci.labyrinth.protocol.model.GamePlayer;

import java.util.List;
import java.util.Objects;

/**
 * A server event with the complete game state after every action; it never contains deltas.
 * Corresponds to the message {@code GAME_STATE_UPDATE} in protocol standard 2.0.0.
 * @param data complete game state
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GameStateUpdateMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public GameStateUpdateMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The complete game state.
     * Corresponds to the schema {@code GameStateUpdateData} in protocol standard 2.0.0.
     * @param board complete board including the spare tile
     * @param players all players of the game
     * @param currentTurnInfo active player, turn phase and turn deadline
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "board", required = true)
        Board board,

        @JsonProperty(value = "players", required = true)
        List<GamePlayer> players,

        @JsonProperty(value = "currentTurnInfo", required = true)
        CurrentTurnInfo currentTurnInfo
    ) {

        /**
         * Validates the required properties and defensively copies the player list.
         * @throws IllegalArgumentException if board or currentTurnInfo is null,
         * or players is null or contains null
         */
        public Data {
            if (board == null) {
                throw new IllegalArgumentException("board must not be null");
            }

            if (players == null || players.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException(
                    "players must not be null or contain null"
                );
            }

            if (currentTurnInfo == null) {
                throw new IllegalArgumentException(
                    "currentTurnInfo must not be null"
                );
            }

            players = List.copyOf(players);
        }
    }
}
