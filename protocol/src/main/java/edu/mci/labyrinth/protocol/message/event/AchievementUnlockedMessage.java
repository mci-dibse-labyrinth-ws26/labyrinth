package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;

/**
 * A server event announcing that a player unlocked an achievement.
 * Corresponds to the message {@code ACHIEVEMENT_UNLOCKED} in protocol standard 2.0.0.
 * @param data achievement details
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AchievementUnlockedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public AchievementUnlockedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The achievement details.
     * Corresponds to the schema {@code AchievementUnlockedData} in protocol standard 2.0.0.
     * @param playerId identifier of the player who unlocked the achievement
     * @param achievement achievement name, for example {@code LAEUFER};
     * server-specific free text without a fixed set of values
     * @param description human-readable description of the achievement
     * @param points points awarded for the achievement
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "achievement", required = true)
        String achievement,

        @JsonProperty(value = "description", required = true)
        String description,

        @JsonProperty(value = "points", required = true)
        int points
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if playerId, achievement or description is null
         */
        public Data {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (achievement == null) {
                throw new IllegalArgumentException(
                    "achievement must not be null"
                );
            }

            if (description == null) {
                throw new IllegalArgumentException(
                    "description must not be null"
                );
            }
        }
    }
}
