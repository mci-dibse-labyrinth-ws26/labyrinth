package edu.mci.labyrinth.server.net;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.server.TestClock;
import edu.mci.labyrinth.server.lobby.Lobby;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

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

        ConnectAckMessage ack = assertInstanceOf(ConnectAckMessage.class, anna.received().get(1));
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

        ConnectAckMessage ack = assertInstanceOf(ConnectAckMessage.class, ben.received().get(1));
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
        assertInstanceOf(ConnectAckMessage.class, anna.received().get(anna.received().size() - 2));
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
        assertInstanceOf(ConnectAckMessage.class, login("b", "Anna").received().get(1));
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

    @Test
    @Tag("F-205")
    void sendsLobbyStateAfterConnectAck() {
        FakeConnection anna = login("a", "Anna");

        assertEquals(3, anna.received().size());

        ConnectAckMessage ack = assertInstanceOf(
            ConnectAckMessage.class, anna.received().get(1));

        LobbyStateMessage state = assertInstanceOf(
            LobbyStateMessage.class, anna.received().get(2));

        assertEquals(1, state.data().players().size());
        assertFalse(state.data().canStart());

        LobbyPlayer player = state.data().players().get(0);

        assertEquals(ack.data().playerId(), player.playerId());
        assertEquals("Anna", player.username());
        assertEquals(PlayerColor.RED, player.playerColor());
        assertTrue(player.isAdmin());
        assertTrue(player.isConnected());
        assertFalse(player.isAiControlled());
    }

    @Test
    @Tag("F-205")
    void broadcastsLobbyStateToAllPlayers() {
        FakeConnection anna = login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        LobbyStateMessage annaState = assertInstanceOf(
            LobbyStateMessage.class, anna.last());

        LobbyStateMessage benState = assertInstanceOf(
            LobbyStateMessage.class, ben.last());

        assertEquals(annaState, benState);
        assertEquals(2, annaState.data().players().size());
        assertTrue(annaState.data().canStart());

        LobbyPlayer first = annaState.data().players().get(0);
        LobbyPlayer second = annaState.data().players().get(1);

        assertEquals("Anna", first.username());
        assertEquals("Ben", second.username());

        assertEquals(PlayerColor.RED, first.playerColor());
        assertEquals(PlayerColor.BLUE, second.playerColor());

        assertTrue(first.isAdmin());
        assertFalse(second.isAdmin());
    }

    @Test
    @Tag("F-205")
    @Tag("F-207")
    @Tag("A-35")
    void broadcastsAdminHandoverAfterConnectionLoss() {
        FakeConnection anna = login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        handler.onClose(anna);

        LobbyStateMessage state = assertInstanceOf(
            LobbyStateMessage.class, ben.last());

        assertEquals(1, state.data().players().size());
        assertFalse(state.data().canStart());

        LobbyPlayer remaining = state.data().players().get(0);

        assertEquals("Ben", remaining.username());
        assertTrue(remaining.isAdmin());
        assertEquals(PlayerColor.BLUE, remaining.playerColor());
    }

    @Test
    @Tag("F-205")
    void broadcastsLobbyStateAfterDisconnect() {
        FakeConnection anna = login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        int messagesBefore = ben.received().size();

        handler.onMessage(ben,
            "{\"type\":\"DISCONNECT\",\"data\":{}}");

        LobbyStateMessage state = assertInstanceOf(
            LobbyStateMessage.class, anna.last());

        assertEquals(1, state.data().players().size());
        assertEquals("Anna", state.data().players().get(0).username());
        assertTrue(state.data().players().get(0).isAdmin());
        assertFalse(state.data().canStart());

        assertEquals(messagesBefore, ben.received().size());
    }

    @Test
    @Tag("V-13")
    void rejectsStartGameFromNonAdmin() {
        login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        var membersBefore = lobby.members();

        handler.onMessage(ben, startGameJson(7, 7));

        assertError(ben, ErrorCode.NOT_ADMIN, "START_GAME");
        assertFalse(lobby.isGameRunning());
        assertEquals(membersBefore, lobby.members());
    }

    @Test
    @Tag("V-14")
    void rejectsStartGameWithOnlyOnePlayer() {
        FakeConnection anna = login("a", "Anna");

        var membersBefore = lobby.members();

        handler.onMessage(anna, startGameJson(7, 7));

        assertError(anna, ErrorCode.NOT_ENOUGH_PLAYERS, "START_GAME");
        assertFalse(lobby.isGameRunning());
        assertEquals(membersBefore, lobby.members());
    }

    @Test
    @Tag("V-15")
    @Tag("F-202")
    void rejectsStartGameWithInvalidConfiguration() {
        FakeConnection anna = login("a", "Anna");
        login("b", "Ben");

        var membersBefore = lobby.members();

        handler.onMessage(anna, startGameJson(8, 7));

        assertError(anna, ErrorCode.INVALID_CONFIG, "START_GAME");
        assertFalse(lobby.isGameRunning());
        assertEquals(membersBefore, lobby.members());
    }

    @Test
    @Tag("V-13")
    @Tag("V-14")
    @Tag("V-15")
    @Tag("F-206")
    void adminStartsGameWithValidConfiguration() {
        FakeConnection anna = login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        var membersBefore = lobby.members();

        handler.onMessage(anna, startGameJson(7, 7));

        assertTrue(lobby.isGameRunning());
        assertEquals(membersBefore, lobby.members());

        LobbyStateMessage annaState = assertInstanceOf(
            LobbyStateMessage.class, anna.last());

        LobbyStateMessage benState = assertInstanceOf(
            LobbyStateMessage.class, ben.last());

        assertFalse(annaState.data().canStart());
        assertEquals(annaState, benState);
    }

    @Test
    void rejectsStartGameWhileGameIsRunning() {
        FakeConnection anna = login("a", "Anna");
        login("b", "Ben");

        handler.onMessage(anna, startGameJson(7, 7));
        assertTrue(lobby.isGameRunning());

        handler.onMessage(anna, startGameJson(9, 9));

        assertError(anna, ErrorCode.INVALID_TURN_PHASE, "START_GAME");
        assertTrue(lobby.isGameRunning());
    }

    @Test
    @Tag("A-21")
    void logsAndIgnoresDeviatingTurnTimeout() {
        FakeConnection anna = login("a", "Anna");
        login("b", "Ben");

        Logger logger = (Logger) LoggerFactory.getLogger(
            ConnectionHandler.class);

        Level previousLevel = logger.getLevel();

        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();

        logger.addAppender(appender);
        logger.setLevel(Level.WARN);

        try {
            handler.onMessage(anna, """
                {
                    "type": "START_GAME",
                    "data": {
                        "boardSize": {
                            "rows": 7,
                            "cols": 7
                        },
                        "turnTimeoutInSeconds": 120
                    }
                }
                """);

            assertTrue(lobby.isGameRunning());

            assertTrue(appender.list.stream().anyMatch(event ->
                event.getLevel() == Level.WARN
                    && event.getFormattedMessage().equals(
                    "Requested turn timeout of 120 s ignored; using 30 s")));

        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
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

    private static String startGameJson(int rows, int cols) {
        return """
            {
                "type": "START_GAME",
                "data": {
                    "boardSize": {
                        "rows": %d,
                        "cols": %d
                    }
                }
            }
            """.formatted(rows, cols);
    }

    private static void assertError(FakeConnection connection, ErrorCode code, String type) {
        ErrorMessage error = assertInstanceOf(ErrorMessage.class, connection.last());
        assertEquals(code, error.data().errorCode());
        assertEquals(type, error.data().correlationType());
    }
}
