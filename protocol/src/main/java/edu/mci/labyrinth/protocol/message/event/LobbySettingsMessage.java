package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.GameSettingLimit;
import edu.mci.labyrinth.protocol.model.GameSettings;
import java.util.Map;

/**
 * A server event with the current lobby settings, sent after joining and after every
 * accepted change.
 * @param data lobby settings
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LobbySettingsMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public LobbySettingsMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The lobby settings with their default values and allowed ranges.
     * @param settings current settings, used by the next {@code START_GAME}
     * @param defaults default settings of the server
     * @param limits allowed range per setting; the key is the property name in
     * {@link GameSettings}, and {@code boardSize} applies to rows and columns
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "settings", required = true)
        GameSettings settings,

        @JsonProperty(value = "defaults", required = true)
        GameSettings defaults,

        @JsonProperty(value = "limits", required = true)
        Map<String, GameSettingLimit> limits
    ) {

        /**
         * Validates the required properties and defensively copies the limits.
         * @throws IllegalArgumentException if settings, defaults or limits is null,
         * or limits contains a null value
         */
        public Data {
            if (settings == null) {
                throw new IllegalArgumentException("settings must not be null");
            }

            if (defaults == null) {
                throw new IllegalArgumentException("defaults must not be null");
            }

            if (limits == null) {
                throw new IllegalArgumentException("limits must not be null");
            }

            for (GameSettingLimit limit : limits.values()) {
                if (limit == null) {
                    throw new IllegalArgumentException("limits must not contain null");
                }
            }

            limits = Map.copyOf(limits);
        }
    }
}
