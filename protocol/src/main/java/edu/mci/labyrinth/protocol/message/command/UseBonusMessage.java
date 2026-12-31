package edu.mci.labyrinth.protocol.message.command;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.Push;
import java.util.Map;

/**
 * A client command for using a bonus in two steps: first activating it at the start of the
 * turn, then executing it with a target or a push.
 * @param data bonus-specific payload
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UseBonusMessage(
    @JsonProperty(value = "data", required = true)
    Data data
) implements Message {

    /**
     * Validates the message payload.
     * @throws IllegalArgumentException if data is null
     */
    public UseBonusMessage {
        if (data == null) {
            throw new IllegalArgumentException("data must not be null");
        }
    }

    /**
     * A bonus payload, either for activating or for executing a bonus.
     */
    @JsonDeserialize(using = UseBonusDataDeserializer.class)
    public sealed interface Data
        permits ActivateData, BeamData, SwapData, PushFixedData {

        /**
         * Returns the bonus this payload belongs to.
         * @return type of the bonus
         */
        @JsonProperty("bonusType")
        BonusType bonusType();
    }

    /**
     * The payload for activating any bonus in {@code WAITING_FOR_BONUS_USE}.
     * {@code PUSH_TWICE} is only activated; its pushes are sent with {@code PUSH_TILE}.
     * Corresponds to the schema {@code UseBonusActivateData} in protocol standard 4.0.0.
     * @param bonusType bonus to activate
     */
    public record ActivateData(BonusType bonusType) implements Data {

        /**
         * Validates the activation payload.
         * @throws IllegalArgumentException if bonusType is null
         */
        public ActivateData {
            if (bonusType == null) {
                throw new IllegalArgumentException("bonusType must not be null");
            }
        }

        /**
         * Returns the parameters, which are always empty for an activation.
         * @return empty map, written as {@code {}}
         */
        @JsonProperty("params")
        public Map<String, Object> params() {
            return Map.of();
        }
    }

    /**
     * The payload for executing an activated {@code BEAM}: teleporting the own figure.
     * Corresponds to the schema {@code UseBonusBeamData} in protocol standard 4.0.0.
     * @param params teleport parameters
     */
    public record BeamData(
        @JsonProperty(value = "params", required = true)
        BeamParams params
    ) implements Data {

        /**
         * Validates the teleport payload.
         * @throws IllegalArgumentException if params is null
         */
        public BeamData {
            if (params == null) {
                throw new IllegalArgumentException("params must not be null");
            }
        }

        @Override
        public BonusType bonusType() {
            return BonusType.BEAM;
        }
    }

    /**
     * The teleport parameters.
     * @param targetCoordinates target board position
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BeamParams(
        @JsonProperty(value = "targetCoordinates", required = true)
        Coordinates targetCoordinates
    ) {

        /**
         * Validates the teleport parameters.
         * @throws IllegalArgumentException if targetCoordinates is null
         */
        public BeamParams {
            if (targetCoordinates == null) {
                throw new IllegalArgumentException(
                    "targetCoordinates must not be null"
                );
            }
        }
    }

    /**
     * The payload for executing an activated {@code SWAP}: swapping player positions.
     * Corresponds to the schema {@code UseBonusSwapData} in protocol standard 4.0.0.
     * @param params swap parameters
     */
    public record SwapData(
        @JsonProperty(value = "params", required = true)
        SwapParams params
    ) implements Data {

        /**
         * Validates the swap payload.
         * @throws IllegalArgumentException if params is null
         */
        public SwapData {
            if (params == null) {
                throw new IllegalArgumentException("params must not be null");
            }
        }

        @Override
        public BonusType bonusType() {
            return BonusType.SWAP;
        }
    }

    /**
     * The swap parameters.
     * @param targetPlayerId identifier of the other player
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SwapParams(
        @JsonProperty(value = "targetPlayerId", required = true)
        String targetPlayerId
    ) {

        /**
         * Validates the swap parameters.
         * @throws IllegalArgumentException if targetPlayerId is null
         */
        public SwapParams {
            if (targetPlayerId == null) {
                throw new IllegalArgumentException(
                    "targetPlayerId must not be null"
                );
            }
        }
    }

    /**
     * The payload for executing an activated {@code PUSH_FIXED}: pushing a normally fixed
     * row or column.
     * @param params push parameters
     */
    public record PushFixedData(
        @JsonProperty(value = "params", required = true)
        Push params
    ) implements Data {

        /**
         * Validates the push payload.
         * @throws IllegalArgumentException if params is null
         */
        public PushFixedData {
            if (params == null) {
                throw new IllegalArgumentException("params must not be null");
            }
        }

        @Override
        public BonusType bonusType() {
            return BonusType.PUSH_FIXED;
        }
    }
}
