package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.server.ServerVersion;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.Lobby;
import java.time.Duration;
import java.time.InstantSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.model.TurnState;

/**
 * Tests the running server over a real WebSocket connection with a test client.
 */
class LabyrinthServerTest {

    private static final String PASS_MOVE = "{\"type\":\"PASS_MOVE\",\"data\":{}}";

    private LabyrinthServer server;

    @BeforeEach
    void startServer() {
        server = LabyrinthServer.start(0, ServerVersion.current());
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    @Tag("F-203")
    @Tag("A-39")
    void sendsServerInfoWithProjectVersion() throws Exception {
        try (TestClient client = TestClient.connect(server.port())) {
            ServerInfoMessage info = assertInstanceOf(ServerInfoMessage.class, client.receive());

            assertEquals(ServerVersion.current(), info.data().serverVersion());
            assertTrue(info.data().serverTime().endsWith("Z"));
        }
    }

    @Test
    @Tag("F-204")
    @Tag("V-16")
    void playersLogInAndGetColorsInJoinOrder() throws Exception {
        try (TestClient anna = TestClient.connect(server.port());
                TestClient ben = TestClient.connect(server.port())) {
            ConnectAckMessage annaAck = assertInstanceOf(ConnectAckMessage.class,
                    login(anna, "Anna"));
            ConnectAckMessage benAck = assertInstanceOf(ConnectAckMessage.class,
                    login(ben, "Ben"));

            assertEquals(PlayerColor.RED, annaAck.data().playerColor());
            assertTrue(annaAck.data().isAdmin());
            assertEquals(PlayerColor.BLUE, benAck.data().playerColor());
        }
    }

    @Test
    @Tag("V-16")
    void rejectsTakenUsername() throws Exception {
        try (TestClient anna = TestClient.connect(server.port());
                TestClient other = TestClient.connect(server.port())) {
            login(anna, "Anna");

            ErrorMessage error = assertInstanceOf(ErrorMessage.class, login(other, "ANNA"));

            assertEquals(ErrorCode.USERNAME_TAKEN, error.data().errorCode());
        }
    }

    @Test
    @Tag("V-01")
    void rejectsInvalidMessage() throws Exception {
        try (TestClient client = TestClient.connect(server.port())) {
            client.receive();

            client.send("this is not json");

            ErrorMessage error = assertInstanceOf(ErrorMessage.class, client.receive());
            assertEquals(ErrorCode.INVALID_COMMAND, error.data().errorCode());
        }
    }

    @Test
    @Tag("V-01")
    void rejectsMessageOfSixtyFourKibibytes() throws Exception {
        try (TestClient client = TestClient.connect(server.port())) {
            client.receive();

            client.send("x".repeat(MessageValidator.MAX_MESSAGE_BYTES));

            ErrorMessage error = assertInstanceOf(ErrorMessage.class, client.receive());
            assertEquals(ErrorCode.INVALID_COMMAND, error.data().errorCode());
        }
    }

    @Test
    @Tag("V-17")
    void rejectsMessagesSentFasterThanAllowed() throws Exception {
        try (TestClient client = TestClient.connect(server.port())) {
            client.receive();

            int messages = 40;
            for (int message = 0; message < messages; message++) {
                client.send(PASS_MOVE);
            }

            int tooFast = 0;
            int notConnected = 0;
            for (int answer = 0; answer < messages; answer++) {
                ErrorMessage error = assertInstanceOf(ErrorMessage.class, client.receive());
                if (error.data().errorCode() == ErrorCode.INVALID_COMMAND) {
                    tooFast++;
                } else {
                    notConnected++;
                }
            }

            // The first 20 pass the rate check and fail only because nobody logged in.
            assertTrue(notConnected >= MessageRateLimiter.MAX_MESSAGES_PER_SECOND);
            assertTrue(tooFast > 0, "messages above the rate must be rejected");
        }
    }

    @Test
    void closesConnectionAfterTooManyRejections() throws Exception {
        try (TestClient client = TestClient.connect(server.port())) {
            client.receive();

            for (int message = 0; message <= ConnectionHandler.MAX_REJECTIONS; message++) {
                client.send("not json");
            }

            assertEquals(ClientConnection.POLICY_VIOLATION, client.awaitClose());
        }
    }

    @Test
    @Tag("A-40")
    void disconnectFreesNameForNextPlayer() throws Exception {
        try (TestClient anna = TestClient.connect(server.port())) {
            login(anna, "Anna");
            anna.send("{\"type\":\"DISCONNECT\",\"data\":{}}");
            assertEquals(ClientConnection.NORMAL_CLOSURE, anna.awaitClose());
        }

        try (TestClient again = TestClient.connect(server.port())) {
            ConnectAckMessage ack = assertInstanceOf(ConnectAckMessage.class,
                    login(again, "Anna"));
            assertEquals(PlayerColor.RED, ack.data().playerColor());
        }
    }

    @Test
    @Tag("A-47")
    void closesConnectionWithoutConnectAfterDeadline() throws Exception {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            ConnectionHandler handler = new ConnectionHandler(new Lobby(4), new MessageCodec(),
                    InstantSource.system(), scheduler, Duration.ofMillis(300), "test");
            LabyrinthServer shortDeadline = LabyrinthServer.start(0, handler);
            try (TestClient silent = TestClient.connect(shortDeadline.port());
                    TestClient polite = TestClient.connect(shortDeadline.port())) {
                silent.receive();
                login(polite, "Anna");

                assertEquals(ClientConnection.POLICY_VIOLATION, silent.awaitClose());
                polite.send(PASS_MOVE);
                assertInstanceOf(ErrorMessage.class, polite.receive());
            } finally {
                shortDeadline.stop();
            }
        }
    }

    @Test
    void closesSilentConnectionAfterIdleTimeoutWithoutPings() throws Exception {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            LabyrinthServer idle = LabyrinthServer.start(0, handler(scheduler),
                    Duration.ofSeconds(10), Duration.ofMillis(500));
            try (TestClient anna = TestClient.connect(idle.port())) {
                login(anna, "Anna");

                // Jetty's own idle timeout, as seen before pings were enabled.
                assertEquals(1001, anna.awaitClose());
            } finally {
                idle.stop();
            }
        }
    }

    @Test
    void pingsKeepWaitingPlayerConnected() throws Exception {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            LabyrinthServer pinging = LabyrinthServer.start(0, handler(scheduler),
                    Duration.ofMillis(100), Duration.ofMillis(500));
            try (TestClient anna = TestClient.connect(pinging.port())) {
                login(anna, "Anna");

                Thread.sleep(1500);

                assertFalse(anna.isClosed(), "player in the lobby must stay connected");
                assertTrue(anna.pings() >= 3, "server must ping, got " + anna.pings());
                anna.send(PASS_MOVE);
                assertInstanceOf(ErrorMessage.class, anna.receive());
            } finally {
                pinging.stop();
            }
        }
    }

    @Test
    @Tag("F-206")
    @Tag("A-20")
    void serverOperatorCanStartGame() throws Exception {
        try (TestClient anna = TestClient.connect(server.port());
             TestClient ben = TestClient.connect(server.port())) {

            login(anna, "Anna");
            login(ben, "Ben");

            assertTrue(server.startGame());
            assertFalse(server.startGame());
        }
    }

    @Test
    @Tag("F-210")
    @Tag("F-211")
    void completeTurnOverWebSocket() throws Exception {
        try (TestClient anna = TestClient.connect(server.port());
             TestClient ben = TestClient.connect(server.port())) {
            var annaAck = assertInstanceOf(ConnectAckMessage.class, login(anna, "Anna"));
            login(ben, "Ben");
            assertInstanceOf(LobbyStateMessage.class, anna.receive());
            assertTrue(server.startGame());
            for (TestClient client : java.util.List.of(anna, ben)) {
                assertInstanceOf(LobbyStateMessage.class, client.receive());
                assertInstanceOf(GameStartedMessage.class, client.receive());
            }
            var initial = assertInstanceOf(GameStateUpdateMessage.class, anna.receive());
            assertEquals(initial, ben.receive());
            assertInstanceOf(NextTreasureMessage.class, anna.receive());
            assertInstanceOf(NextTreasureMessage.class, ben.receive());
            TestClient active = initial.data().currentTurnInfo().activePlayerId()
                .equals(annaAck.data().playerId()) ? anna : ben;
            active.send("""
                {"type":"PUSH_TILE","data":{"rowIndex":1,"columnIndex":0,"rotation":0,"direction":"RIGHT"}}
                """);
            assertPhase(anna, ben, TurnState.WAITING_FOR_BONUS_USE);
            active.send(PASS_MOVE);
            assertPhase(anna, ben, TurnState.WAITING_FOR_MOVE);
            active.send(PASS_MOVE);
            var next = assertPhase(anna, ben, TurnState.WAITING_FOR_PUSH);
            assertFalse(initial.data().currentTurnInfo().activePlayerId()
                .equals(next.data().currentTurnInfo().activePlayerId()));
        }
    }

    private static GameStateUpdateMessage assertPhase(TestClient anna, TestClient ben, TurnState phase)
        throws Exception {
        var state = assertInstanceOf(GameStateUpdateMessage.class, anna.receive());
        assertEquals(state, ben.receive());
        assertEquals(phase, state.data().currentTurnInfo().turnState());
        return state;
    }

    @Test
    @Tag("V-14")
    void serverOperatorCannotStartWithOnePlayer() throws Exception {
        try (TestClient anna = TestClient.connect(server.port())) {

            login(anna, "Anna");

            assertFalse(server.startGame());
        }
    }

    @Test
    @Tag("F-201")
    @Tag("A-36")
    void serverOperatorStartUsesDefaultSettingsFromServerWindow() throws Exception {
        GameStartSettings nineByNine = new GameStartSettings(9, 9, 4, 6, 1800, 3);
        LabyrinthServer configured = LabyrinthServer.start(0, new Lobby(4),
                ServerVersion.current(), false, Duration.ofSeconds(60), nineByNine);
        try (TestClient anna = TestClient.connect(configured.port());
             TestClient ben = TestClient.connect(configured.port())) {
            login(anna, "Anna");
            login(ben, "Ben");
            // Anna also gets the lobby state that announces Ben.
            assertInstanceOf(LobbyStateMessage.class, anna.receive());

            assertTrue(configured.startGame());

            assertInstanceOf(LobbyStateMessage.class, anna.receive());
            GameStartedMessage started = assertInstanceOf(GameStartedMessage.class,
                    anna.receive());
            assertEquals(9, started.data().rows());
            assertEquals(9, started.data().cols());
        } finally {
            configured.stop();
        }
    }

    @Test
    @Tag("F-201")
    @Tag("A-20")
    void autostartSwitchedOffDoesNotStartFullLobby() throws Exception {
        Lobby lobby = new Lobby(4);
        LabyrinthServer configured = LabyrinthServer.start(0, lobby, ServerVersion.current(),
                false, Duration.ofSeconds(60), GameStartSettings.defaults(4));
        try (TestClient anna = TestClient.connect(configured.port());
             TestClient ben = TestClient.connect(configured.port());
             TestClient carla = TestClient.connect(configured.port());
             TestClient david = TestClient.connect(configured.port())) {
            login(anna, "Anna");
            login(ben, "Ben");
            login(carla, "Carla");
            login(david, "David");

            // With autostart a full lobby would start right away (A-20). Switched off, the game
            // only starts when the server operator asks for it.
            assertFalse(lobby.isGameRunning());
            assertTrue(configured.startGame());
        } finally {
            configured.stop();
        }
    }

    @Test
    @Tag("F-201")
    @Tag("A-20")
    void autostartSwitchedOnStartsFullLobby() throws Exception {
        Lobby lobby = new Lobby(4);
        LabyrinthServer configured = LabyrinthServer.start(0, lobby, ServerVersion.current(),
                true, Duration.ofSeconds(60), GameStartSettings.defaults(4));
        try (TestClient anna = TestClient.connect(configured.port());
             TestClient ben = TestClient.connect(configured.port());
             TestClient carla = TestClient.connect(configured.port());
             TestClient david = TestClient.connect(configured.port())) {
            login(anna, "Anna");
            login(ben, "Ben");
            login(carla, "Carla");
            login(david, "David");

            // The fourth player filled the lobby, so the game is already running and a second
            // start is rejected. startGame() waits until the handler has finished the login.
            assertFalse(configured.startGame());
            assertTrue(lobby.isGameRunning());
        } finally {
            configured.stop();
        }
    }

    private static ConnectionHandler handler(TaskScheduler scheduler) {
        return new ConnectionHandler(new Lobby(4), new MessageCodec(), InstantSource.system(),
                scheduler, "test");
    }

    private static Message login(TestClient client, String username) throws Exception {
        assertInstanceOf(ServerInfoMessage.class, client.receive());
        client.send("{\"type\":\"CONNECT\",\"data\":{\"username\":\"" + username + "\"}}");

        Message response = client.receive();

        if (response instanceof ConnectAckMessage) {
            assertInstanceOf(LobbyStateMessage.class, client.receive());
        }

        return response;
    }
}
