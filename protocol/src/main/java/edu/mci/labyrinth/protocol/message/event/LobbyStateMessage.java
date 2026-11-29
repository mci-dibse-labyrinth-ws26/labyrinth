package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;

import java.util.List;
import java.util.Objects;

/**
 * A server event listing the lobby players after a join or change.
 * Corresponds to the message {@code LOBBY_STATE} in protocol standard 2.0.0.
 * @param data lobby state
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LobbyStateMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public LobbyStateMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The lobby state.
     * Corresponds to the schema {@code LobbyStateData} in protocol standard 2.0.0.
     * @param players players currently in the lobby
     * @param canStart whether the game can be started
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "players", required = true)
        List<LobbyPlayer> players,

        @JsonProperty(value = "canStart", required = true)
        boolean canStart
    ) {

        /**
         * Validates and defensively copies the player list.
         * @throws IllegalArgumentException if players is null or contains null
         */
        public Data {
            if (players == null || players.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException(
                    "players must not be null or contain null"
                );
            }

            players = List.copyOf(players);
        }
    }
}
