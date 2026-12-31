package edu.mci.labyrinth.protocol.message.command;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.GameSettings;

/**
 * A client command of the admin for changing the lobby settings.
 * The server confirms accepted settings with {@code LOBBY_SETTINGS}.
 * @param data requested settings
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateLobbySettingsMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public UpdateLobbySettingsMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The requested settings.
     * @param settings complete settings, including the unchanged values
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "settings", required = true)
        GameSettings settings
    ) {

        /**
         * Validates the required settings.
         * @throws IllegalArgumentException if settings is null
         */
        public Data {
            if (settings == null) {
                throw new IllegalArgumentException("settings must not be null");
            }
        }
    }
}
