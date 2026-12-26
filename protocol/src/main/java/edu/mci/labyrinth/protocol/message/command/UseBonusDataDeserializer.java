package edu.mci.labyrinth.protocol.message.command;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Push;
import java.io.IOException;

/**
 * Reads the payload of {@code USE_BONUS}. The bonus type alone does not decide which record
 * is needed: empty params activate a bonus, params with content execute it.
 */
final class UseBonusDataDeserializer extends JsonDeserializer<UseBonusMessage.Data> {

    @Override
    public UseBonusMessage.Data deserialize(JsonParser parser, DeserializationContext context)
        throws IOException {

        JsonNode data = context.readTree(parser);
        JsonNode typeNode = data.get("bonusType");
        JsonNode params = data.get("params");

        if (typeNode == null || !typeNode.isTextual()) {
            return context.reportInputMismatch(
                UseBonusMessage.Data.class, "bonusType must be a string"
            );
        }

        if (params == null || !params.isObject()) {
            return context.reportInputMismatch(
                UseBonusMessage.Data.class, "params must be an object"
            );
        }

        // Fails if the text is not one of the bonus types.
        BonusType bonusType = context.readTreeAsValue(typeNode, BonusType.class);

        if (params.isEmpty()) {
            return new UseBonusMessage.ActivateData(bonusType);
        }

        return switch (bonusType) {
            case BEAM -> new UseBonusMessage.BeamData(
                context.readTreeAsValue(params, UseBonusMessage.BeamParams.class)
            );
            case SWAP -> new UseBonusMessage.SwapData(
                context.readTreeAsValue(params, UseBonusMessage.SwapParams.class)
            );
            case PUSH_FIXED -> new UseBonusMessage.PushFixedData(
                context.readTreeAsValue(params, Push.class)
            );
            case PUSH_TWICE -> context.reportInputMismatch(
                UseBonusMessage.Data.class, "PUSH_TWICE params must be empty"
            );
        };
    }
}
