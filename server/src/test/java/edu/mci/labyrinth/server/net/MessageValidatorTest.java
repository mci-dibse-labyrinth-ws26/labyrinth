package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.UpdateLobbySettingsMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("V-01")
class MessageValidatorTest {

    private static final String CONNECT = "{\"type\":\"CONNECT\",\"data\":{\"username\":\"Anna\"}}";

    private final MessageValidator validator = new MessageValidator(new MessageCodec());

    @Test
    void acceptsValidClientCommand() throws InvalidCommandException {
        Message message = validator.validate(CONNECT);

        ConnectMessage connect = assertInstanceOf(ConnectMessage.class, message);
        assertEquals("Anna", connect.data().username());
    }

    @Test
    void acceptsCommandWithoutPayloadFields() throws InvalidCommandException {
        assertInstanceOf(DisconnectMessage.class,
                validator.validate("{\"type\":\"DISCONNECT\",\"data\":{}}"));
    }

    @Test
    void acceptsUpdateLobbySettings() throws InvalidCommandException {
        String json = "{\"type\":\"UPDATE_LOBBY_SETTINGS\",\"data\":{\"settings\":{"
                + "\"boardSize\":{\"rows\":7,\"cols\":7},\"maxPlayers\":3,"
                + "\"treasureCardCount\":6,\"gameDurationInSeconds\":1800,"
                + "\"turnTimeoutInSeconds\":30,\"bonusSpawnInterval\":3}}}";

        Message message = validator.validate(json);

        assertInstanceOf(UpdateLobbySettingsMessage.class, message);
        assertEquals("UPDATE_LOBBY_SETTINGS", MessageValidator.typeOf(message));
    }

    @Test
    @Tag("A-46")
    void ignoresUnknownFields() throws InvalidCommandException {
        String json = "{\"type\":\"CONNECT\",\"data\":{\"username\":\"Anna\",\"avatar\":\"cat\"},"
                + "\"requestId\":7}";

        assertInstanceOf(ConnectMessage.class, validator.validate(json));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
        "not json",
        "[1, 2, 3]",
        "{\"type\":\"CONNECT\"",
        "{\"data\":{\"username\":\"Anna\"}}",
        "{\"type\":\"CONNECT\"}",
        "{\"type\":\"\",\"data\":{}}",
    })
    void rejectsTextThatIsNoMessageEnvelope(String text) {
        assertRejected(text, MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void rejectsUnknownTypeAndReportsIt() {
        assertRejected("{\"type\":\"FLY_AWAY\",\"data\":{}}", "FLY_AWAY");
    }

    @Test
    void rejectsMissingRequiredField() {
        assertRejected("{\"type\":\"CONNECT\",\"data\":{}}", MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void rejectsInvalidFieldValue() {
        String tooLong = "a".repeat(51);

        assertRejected("{\"type\":\"CONNECT\",\"data\":{\"username\":\"" + tooLong + "\"}}",
                MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void rejectsServerEventSentByClient() {
        String serverInfo = "{\"type\":\"SERVER_INFO\",\"data\":{\"serverVersion\":\"0.1.0\","
                + "\"serverTime\":\"2026-12-01T10:00:00Z\",\"motd\":\"Hi\"}}";

        assertRejected(serverInfo, MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void acceptsMessageJustBelowSizeLimit() throws InvalidCommandException {
        String text = paddedConnect(MessageValidator.MAX_MESSAGE_BYTES - 1, 'x');

        assertInstanceOf(ConnectMessage.class, validator.validate(text));
    }

    @Test
    void rejectsMessageOfSixtyFourKibibytes() {
        String text = paddedConnect(MessageValidator.MAX_MESSAGE_BYTES, 'x');

        assertRejected(text, MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void countsBytesNotCharacters() {
        // 'ä' takes two bytes in UTF-8: fewer than 64 Ki characters, but more than 64 KiB.
        String text = paddedConnect(MessageValidator.MAX_MESSAGE_BYTES + 1, 'ä');

        assertTrue(text.length() < MessageValidator.MAX_MESSAGE_BYTES);
        assertRejected(text, MessageValidator.UNKNOWN_TYPE);
    }

    @Test
    void namesTypeOfClientCommand() throws InvalidCommandException {
        assertEquals("CONNECT", MessageValidator.typeOf(validator.validate(CONNECT)));
        assertEquals(MessageValidator.UNKNOWN_TYPE, MessageValidator.typeOf(new ServerInfoMessage(
                new ServerInfoMessage.Data("0.1.0", "2026-12-01T10:00:00Z", "Hi"))));
    }

    @Test
    void rejectsMissingTextOrCodec() {
        assertThrows(NullPointerException.class, () -> validator.validate(null));
        assertThrows(NullPointerException.class, () -> new MessageValidator(null));
    }

    private void assertRejected(String text, String expectedType) {
        InvalidCommandException exception =
                assertThrows(InvalidCommandException.class, () -> validator.validate(text));
        assertEquals(expectedType, exception.correlationType());
    }

    /** A valid CONNECT whose unknown field "pad" fills it up to about the given size in bytes. */
    private static String paddedConnect(int targetBytes, char padding) {
        String prefix = "{\"type\":\"CONNECT\",\"data\":{\"username\":\"Anna\"},\"pad\":\"";
        String suffix = "\"}";
        int frameBytes = (prefix + suffix).getBytes(StandardCharsets.UTF_8).length;
        int paddingBytes = String.valueOf(padding).getBytes(StandardCharsets.UTF_8).length;
        int count = (targetBytes - frameBytes + paddingBytes - 1) / paddingBytes;
        String text = prefix + String.valueOf(padding).repeat(count) + suffix;
        if (paddingBytes == 1) {
            assertEquals(targetBytes, text.getBytes(StandardCharsets.UTF_8).length);
        }
        return text;
    }
}
