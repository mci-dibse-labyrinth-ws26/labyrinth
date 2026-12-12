package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.server.TestClock;
import edu.mci.labyrinth.server.lobby.Lobby;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ConnectionHandlerTest {

    private final TestClock clock = new TestClock();
    private final ManualScheduler scheduler = new ManualScheduler();
    private final Lobby lobby = new Lobby(2);
    private final ConnectionHandler handler =
            new ConnectionHandler(lobby, new MessageCodec(), clock, scheduler, "1.2.3");

    @Test
    @Tag("A-47")
    void closesConnectionWithoutConnectAfterTenSeconds() {
        FakeConnection anna = connect("a");

        scheduler.advance(ConnectionHandler.CONNECT_TIMEOUT.minusMillis(1));
        assertFalse(anna.isClosed());

        scheduler.advance(Duration.ofMillis(1));
        assertTrue(anna.isClosed());
        assertEquals(ClientConnection.POLICY_VIOLATION, anna.closeStatus());
    }

    @Test
    @Tag("A-47")
    void loginStopsTheDeadline() {
        FakeConnection anna = login("a", "Anna");

        assertEquals(0, scheduler.pending());
        scheduler.advance(ConnectionHandler.CONNECT_TIMEOUT.plusSeconds(1));

        assertFalse(anna.isClosed());
    }

    @Test
    @Tag("A-47")
    void rejectedLoginKeepsTheDeadlineRunning() {
        login("a", "Anna");
        login("b", "Ben");
        FakeConnection carla = login("c", "Carla");

        scheduler.advance(ConnectionHandler.CONNECT_TIMEOUT);

        assertTrue(carla.isClosed());
    }

    @Test
    @Tag("A-47")
    void closedConnectionStopsTheDeadline() {
        FakeConnection anna = connect("a");

        handler.onClose(anna);
        scheduler.advance(ConnectionHandler.CONNECT_TIMEOUT);

        assertEquals(0, scheduler.pending());
        assertFalse(anna.isClosed());
    }

    @Test
    @Tag("F-203")
    @Tag("A-39")
    void sendsServerInfoRightAfterConnecting() {
        FakeConnection anna = connect("a");

        ServerInfoMessage info = assertInstanceOf(ServerInfoMessage.class, anna.last());
        assertEquals("1.2.3", info.data().serverVersion());
        assertEquals("2026-12-01T10:00:00Z", info.data().serverTime());
        assertEquals(ConnectionHandler.MOTD, info.data().motd());
    }

    @Test
    @Tag("F-204")
    @Tag("V-16")
    void loginAnswersWithConnectAck() {
        FakeConnection anna = connect("a");

        handler.onMessage(anna, connectJson("Anna"));

        ConnectAckMessage ack = assertInstanceOf(ConnectAckMessage.class, anna.last());
        assertEquals("Anna", ack.data().username());
        assertEquals(PlayerColor.RED, ack.data().playerColor());
        assertTrue(ack.data().isAdmin());
        assertEquals(lobby.members().get(0).playerId(), ack.data().playerId());
        assertEquals(lobby.members().get(0).identifierToken(), ack.data().identifierToken());
    }

    @Test
    @Tag("F-204")
    @Tag("A-06")
    void secondPlayerGetsNextColorAndIsNoAdmin() {
        login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        ConnectAckMessage ack = assertInstanceOf(ConnectAckMessage.class, ben.last());
        assertEquals(PlayerColor.BLUE, ack.data().playerColor());
        assertFalse(ack.data().isAdmin());
    }

    @Test
    @Tag("V-16")
    @Tag("A-26")
    void rejectsTakenUsername() {
        login("a", "Anna");
        FakeConnection other = login("b", "anna");

        assertError(other, ErrorCode.USERNAME_TAKEN, "CONNECT");
    }

    @Test
    @Tag("V-16")
    void rejectsLoginWhenLobbyIsFull() {
        login("a", "Anna");
        login("b", "Ben");
        FakeConnection carla = login("c", "Carla");

        assertError(carla, ErrorCode.LOBBY_FULL, "CONNECT");
    }

    @Test
    @Tag("V-16")
    void rejectsLoginWhileGameIsRunning() {
        lobby.setGameRunning(true);

        assertError(login("a", "Anna"), ErrorCode.GAME_ALREADY_STARTED, "CONNECT");
    }

    @Test
    @Tag("A-26")
    @Tag("A-54")
    void rejectsInvalidUsernameAsInvalidCommand() {
        assertError(login("a", " Anna"), ErrorCode.INVALID_COMMAND, "CONNECT");
    }

    @Test
    @Tag("A-47")
    void rejectsSecondConnectOnSameConnection() {
        FakeConnection anna = login("a", "Anna");

        handler.onMessage(anna, connectJson("Anna2"));

        assertError(anna, ErrorCode.INVALID_COMMAND, "CONNECT");
        assertEquals(1, lobby.members().size());
    }

    @Test
    @Tag("V-01")
    void rejectsInvalidMessage() {
        FakeConnection anna = connect("a");

        handler.onMessage(anna, "{\"type\":\"FLY_AWAY\",\"data\":{}}");

        assertError(anna, ErrorCode.INVALID_COMMAND, "FLY_AWAY");
    }

    @Test
    void rejectsGameCommandBeforeLogin() {
        FakeConnection anna = connect("a");

        handler.onMessage(anna, "{\"type\":\"PASS_MOVE\",\"data\":{}}");

        assertError(anna, ErrorCode.PLAYER_NOT_CONNECTED, "PASS_MOVE");
    }

    @Test
    void answersGameCommandAfterLoginAsNotSupportedYet() {
        FakeConnection anna = login("a", "Anna");

        handler.onMessage(anna, "{\"type\":\"PASS_MOVE\",\"data\":{}}");

        assertError(anna, ErrorCode.GENERAL_ERROR, "PASS_MOVE");
    }

    @Test
    @Tag("V-17")
    void rejectsMessagesAboveRate() {
        FakeConnection anna = connect("a");
        for (int message = 0; message < MessageRateLimiter.MAX_MESSAGES_PER_SECOND; message++) {
            handler.onMessage(anna, "{\"type\":\"PASS_MOVE\",\"data\":{}}");
        }

        handler.onMessage(anna, connectJson("Anna"));

        assertError(anna, ErrorCode.INVALID_COMMAND, MessageValidator.UNKNOWN_TYPE);
        assertTrue(lobby.members().isEmpty(), "a rejected CONNECT must not log in");

        clock.advance(Duration.ofMillis(50));
        handler.onMessage(anna, connectJson("Anna"));
        assertInstanceOf(ConnectAckMessage.class, anna.last());
    }

    @Test
    void closesConnectionAfterMoreThanFiftyRejections() {
        FakeConnection anna = login("a", "Anna");

        for (int rejection = 0; rejection < ConnectionHandler.MAX_REJECTIONS; rejection++) {
            clock.advance(Duration.ofSeconds(1));
            handler.onMessage(anna, "not json");
        }
        assertFalse(anna.isClosed());

        handler.onMessage(anna, "not json");

        assertTrue(anna.isClosed());
        assertEquals(ClientConnection.POLICY_VIOLATION, anna.closeStatus());
        assertTrue(lobby.members().isEmpty(), "closed player must leave the lobby");
    }

    @Test
    @Tag("A-40")
    void disconnectLeavesLobbyAndClosesConnection() {
        FakeConnection anna = login("a", "Anna");

        handler.onMessage(anna, "{\"type\":\"DISCONNECT\",\"data\":{}}");

        assertTrue(lobby.members().isEmpty());
        assertEquals(ClientConnection.NORMAL_CLOSURE, anna.closeStatus());
    }

    @Test
    @Tag("A-40")
    void disconnectBeforeLoginOnlyClosesConnection() {
        FakeConnection anna = connect("a");

        handler.onMessage(anna, "{\"type\":\"DISCONNECT\",\"data\":{}}");

        assertEquals(ClientConnection.NORMAL_CLOSURE, anna.closeStatus());
    }

    @Test
    @Tag("A-40")
    void lostConnectionFreesSeat() {
        FakeConnection anna = login("a", "Anna");

        handler.onClose(anna);

        assertTrue(lobby.members().isEmpty());
        assertInstanceOf(ConnectAckMessage.class, login("b", "Anna").last());
    }

    @Test
    void ignoresEventsOfUnknownConnection() {
        FakeConnection stranger = new FakeConnection("x");

        handler.onMessage(stranger, connectJson("Anna"));
        handler.onClose(stranger);

        assertTrue(stranger.received().isEmpty());
        assertTrue(lobby.members().isEmpty());
    }

    @Test
    void rejectsMissingArguments() {
        MessageCodec codec = new MessageCodec();
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(null, codec, clock, scheduler, "1"));
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(lobby, null, clock, scheduler, "1"));
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(lobby, codec, null, scheduler, "1"));
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(lobby, codec, clock, null, "1"));
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(lobby, codec, clock, scheduler, null));
        assertThrows(NullPointerException.class,
                () -> new ConnectionHandler(lobby, codec, clock, scheduler, null, "1"));
    }

    private FakeConnection connect(String id) {
        FakeConnection connection = new FakeConnection(id);
        handler.onConnect(connection);
        return connection;
    }

    private FakeConnection login(String id, String username) {
        FakeConnection connection = connect(id);
        handler.onMessage(connection, connectJson(username));
        return connection;
    }

    private static String connectJson(String username) {
        return "{\"type\":\"CONNECT\",\"data\":{\"username\":\"" + username + "\"}}";
    }

    private static void assertError(FakeConnection connection, ErrorCode code, String type) {
        ErrorMessage error = assertInstanceOf(ErrorMessage.class, connection.last());
        assertEquals(code, error.data().errorCode());
        assertEquals(type, error.data().correlationType());
    }
}
