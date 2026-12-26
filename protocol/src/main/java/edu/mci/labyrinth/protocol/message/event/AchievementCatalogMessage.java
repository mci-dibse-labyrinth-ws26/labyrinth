package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import edu.mci.labyrinth.protocol.message.Message;
import java.util.List;

/**
 * A server event with all achievements that can be awarded in the current game, sent
 * directly after {@code GAME_STARTED} and again after a reconnect.
 * @param data achievement catalog
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AchievementCatalogMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public AchievementCatalogMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * The achievement catalog.
     * Corresponds to the schema {@code AchievementCatalogData} in protocol standard 4.0.0.
     * @param achievements achievements of the current game; may be empty
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(
        @JsonProperty(value = "achievements", required = true)
        List<Achievement> achievements
    ) {

        /**
         * Validates and defensively copies the achievements.
         * @throws IllegalArgumentException if achievements is null or contains null
         */
        public Data {
            if (achievements == null) {
                throw new IllegalArgumentException("achievements must not be null");
            }

            for (Achievement achievement : achievements) {
                if (achievement == null) {
                    throw new IllegalArgumentException("achievements must not contain null");
                }
            }

            achievements = List.copyOf(achievements);
        }
    }

    /**
     * One achievement of the catalog.
     * Corresponds to an entry of {@code AchievementCatalogData.achievements} in protocol
     * @param achievement identifier, for example {@code RUNNER}; spelled exactly as in
     * {@code GameStats.achievements}, without a fixed set of values
     * @param description condition of the achievement, understandable for players
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Achievement(
        @JsonProperty(value = "achievement", required = true)
        String achievement,

        @JsonProperty(value = "description", required = true)
        String description
    ) {

        /**
         * Validates the required properties.
         * @throws IllegalArgumentException if achievement or description is null
         */
        public Achievement {
            if (achievement == null) {
                throw new IllegalArgumentException("achievement must not be null");
            }

            if (description == null) {
                throw new IllegalArgumentException("description must not be null");
            }
        }
    }
}
