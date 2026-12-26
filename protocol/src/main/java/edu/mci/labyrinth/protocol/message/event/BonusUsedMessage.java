package edu.mci.labyrinth.protocol.message.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.Push;
import java.util.List;
import java.util.Objects;

/**
 * A server event announcing that the effect of an activated bonus is complete; for
 * {@code PUSH_TWICE} it is sent after the second push.
 * A complete {@code GAME_STATE_UPDATE} with the binding state follows.
 * Corresponds to the message {@code BONUS_USED} in protocol standard 4.0.0.
 * @param data bonus-specific payload
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BonusUsedMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public BonusUsedMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * A bonus payload identified by its required bonusType field.
     * The type of the details depends on the bonus type, as in {@code BonusUsedData}
     * of protocol standard 4.0.0.
     */
    @JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "bonusType"
    )
    @JsonSubTypes({
        @JsonSubTypes.Type(value = BeamData.class, name = "BEAM"),
        @JsonSubTypes.Type(value = SwapData.class, name = "SWAP"),
        @JsonSubTypes.Type(value = PushFixedData.class, name = "PUSH_FIXED"),
        @JsonSubTypes.Type(value = PushTwiceData.class, name = "PUSH_TWICE")
    })
    public sealed interface Data
        permits BeamData, SwapData, PushFixedData, PushTwiceData {

        /**
         * Returns the player who used the bonus.
         * @return identifier of the player
         */
        String playerId();
    }

    /**
     * The payload after teleporting a figure.
     * Corresponds to the schema {@code BonusUsedBeamData} in protocol standard 4.0.0.
     * @param playerId identifier of the player who used the bonus
     * @param details teleport result
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BeamData(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "details", required = true)
        BeamDetails details
    ) implements Data {

        /**
         * Validates the teleport payload.
         * @throws IllegalArgumentException if playerId or details is null
         */
        public BeamData {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (details == null) {
                throw new IllegalArgumentException("details must not be null");
            }
        }
    }

    /**
     * The teleport result.
     * Corresponds to {@code details} in the schema {@code BonusUsedBeamData} in protocol standard 4.0.0.
     * @param targetCoordinates board position the figure was moved to
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BeamDetails(
        @JsonProperty(value = "targetCoordinates", required = true)
        Coordinates targetCoordinates
    ) {

        /**
         * Validates the teleport result.
         * @throws IllegalArgumentException if targetCoordinates is null
         */
        public BeamDetails {
            if (targetCoordinates == null) {
                throw new IllegalArgumentException(
                    "targetCoordinates must not be null"
                );
            }
        }
    }

    /**
     * The payload after swapping player positions.
     * Corresponds to the schema {@code BonusUsedSwapData} in protocol standard 4.0.0.
     * @param playerId identifier of the player who used the bonus
     * @param details swap result
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SwapData(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "details", required = true)
        SwapDetails details
    ) implements Data {

        /**
         * Validates the swap payload.
         * @throws IllegalArgumentException if playerId or details is null
         */
        public SwapData {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (details == null) {
                throw new IllegalArgumentException("details must not be null");
            }
        }
    }

    /**
     * The swap result.
     * Corresponds to {@code details} in the schema {@code BonusUsedSwapData} in protocol standard 4.0.0.
     * @param swappedWithPlayerId identifier of the player whose position was exchanged
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SwapDetails(
        @JsonProperty(value = "swappedWithPlayerId", required = true)
        String swappedWithPlayerId
    ) {

        /**
         * Validates the swap result.
         * @throws IllegalArgumentException if swappedWithPlayerId is null
         */
        public SwapDetails {
            if (swappedWithPlayerId == null) {
                throw new IllegalArgumentException(
                    "swappedWithPlayerId must not be null"
                );
            }
        }
    }

    /**
     * The payload after pushing a normally fixed row or column.
     * Corresponds to the schema {@code BonusUsedPushFixedData} in protocol standard 4.0.0.
     * @param playerId identifier of the player who used the bonus
     * @param details executed push
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PushFixedData(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "details", required = true)
        Push details
    ) implements Data {

        /**
         * Validates the push payload.
         * @throws IllegalArgumentException if playerId or details is null
         */
        public PushFixedData {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (details == null) {
                throw new IllegalArgumentException("details must not be null");
            }
        }
    }

    /**
     * The payload after both pushes of {@code PUSH_TWICE}.
     * Corresponds to the schema {@code BonusUsedPushTwiceData} in protocol standard 4.0.0.
     * @param playerId identifier of the player who used the bonus
     * @param details executed pushes
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PushTwiceData(
        @JsonProperty(value = "playerId", required = true)
        String playerId,

        @JsonProperty(value = "details", required = true)
        PushTwiceDetails details
    ) implements Data {

        /**
         * Validates the payload of both pushes.
         * @throws IllegalArgumentException if playerId or details is null
         */
        public PushTwiceData {
            if (playerId == null) {
                throw new IllegalArgumentException("playerId must not be null");
            }

            if (details == null) {
                throw new IllegalArgumentException("details must not be null");
            }
        }
    }

    /**
     * The two executed pushes.
     * Corresponds to {@code details} in the schema {@code BonusUsedPushTwiceData} in protocol standard 4.0.0.
     * @param pushes exactly two pushes, in the order they were executed
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PushTwiceDetails(
        @JsonProperty(value = "pushes", required = true)
        List<Push> pushes
    ) {

        /**
         * Validates and defensively copies the pushes.
         * @throws IllegalArgumentException if pushes is null, contains null
         * or does not contain exactly two pushes
         */
        public PushTwiceDetails {
            if (pushes == null || pushes.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException(
                    "pushes must not be null or contain null"
                );
            }

            if (pushes.size() != 2) {
                throw new IllegalArgumentException(
                    "pushes must contain exactly two pushes"
                );
            }

            pushes = List.copyOf(pushes);
        }
    }
}
