package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.protocol.codec.InvalidMessageException;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.codec.MessageCodec.UnknownMessageTypeException;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.command.RematchRequestMessage;
import edu.mci.labyrinth.protocol.message.command.SetAiModeMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.command.UseBonusMessage;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;

/**
 * Checks that an incoming text is a valid client command (V-01).
 *
 * <p>A message is valid if it is smaller than {@value #MAX_MESSAGE_BYTES} bytes, is JSON of
 * the form {@code {type, data}}, names a known client command and contains all required
 * fields. Unknown fields are ignored (A-46). The size is checked first, so oversized texts are
 * never parsed.
 */
public final class MessageValidator {

    /** Messages must be smaller than this many bytes in UTF-8, i.e. smaller than 64 KiB. */
    public static final int MAX_MESSAGE_BYTES = 64 * 1024;

    /** Correlation type used when the type of a rejected message cannot be read. */
    public static final String UNKNOWN_TYPE = "UNKNOWN";

    /** Messages a client may send; server events sent by a client are rejected. */
    private static final Set<Class<? extends Message>> CLIENT_COMMANDS = Set.of(
            ConnectMessage.class,
            DisconnectMessage.class,
            StartGameMessage.class,
            PushTileMessage.class,
            MoveFigureMessage.class,
            PassMoveMessage.class,
            UseBonusMessage.class,
            SetAiModeMessage.class,
            RematchRequestMessage.class);

    private final MessageCodec codec;

    /**
     * Creates a validator that reads messages with the given codec.
     *
     * @param codec converts JSON text to protocol messages
     */
    public MessageValidator(MessageCodec codec) {
        this.codec = Objects.requireNonNull(codec, "Codec must not be null");
    }

    /**
     * Checks an incoming text and returns the client command it contains.
     *
     * @param text the text received over the WebSocket connection
     * @return the decoded client command
     * @throws InvalidCommandException if the text is not a valid client command
     */
    public Message validate(String text) throws InvalidCommandException {
        Objects.requireNonNull(text, "Text must not be null");

        // Every character takes at least one byte, so long texts are rejected without encoding.
        if (text.length() >= MAX_MESSAGE_BYTES
                || text.getBytes(StandardCharsets.UTF_8).length >= MAX_MESSAGE_BYTES) {
            throw new InvalidCommandException(UNKNOWN_TYPE,
                    "Message must be smaller than " + MAX_MESSAGE_BYTES + " bytes");
        }

        Message message;
        try {
            message = codec.decode(text);
        } catch (UnknownMessageTypeException exception) {
            throw new InvalidCommandException(exception.getType(),
                    "Unknown message type: " + exception.getType());
        } catch (InvalidMessageException exception) {
            throw new InvalidCommandException(UNKNOWN_TYPE, exception.getMessage());
        }

        if (!CLIENT_COMMANDS.contains(message.getClass())) {
            throw new InvalidCommandException(UNKNOWN_TYPE,
                    "Clients must not send " + message.getClass().getSimpleName());
        }
        return message;
    }
}
