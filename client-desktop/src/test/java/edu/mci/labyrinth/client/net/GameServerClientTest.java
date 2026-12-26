package edu.mci.labyrinth.client.net;

import static edu.mci.labyrinth.client.net.FakeGameServer.player;
import static edu.mci.labyrinth.client.net.GameMessages.at;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.net.GameServerClient.State;
import edu.mci.labyrinth.core.BoardGenerator;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.GameOverReason;
import edu.mci.labyrinth.protocol.model.GameStats;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.RankingEntry;
import edu.mci.labyrinth.protocol.model.ScoreBreakdown;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.io.IOException;
import java.net.ConnectException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class GameServerClientTest {

    private static final ServerEntry SERVER = ServerEntry.direct("localhost", 9000);
    private static final LobbyPlayer JULIA = player("p1", "Julia", PlayerColor.RED, true);
    private static final LobbyPlayer ANNA = player("p2", "Anna", PlayerColor.BLUE, false);

    private static final Push PUSH = new Push(1, 0, 2, Direction.RIGHT);

    private final FakeGameServer server = new FakeGameServer();
    private final GameServerClient client = server.newClient();

    /** A state with Julia at the start corner and Anna on the move. */
    private static GameStateUpdateMessage state(TurnState phase) {
        var setup = BoardGenerator.generate(new GameConfig(7, 7, 2, 2),
                List.of(edu.mci.labyrinth.core.PlayerColor.RED,
                        edu.mci.labyrinth.core.PlayerColor.BLUE), 39L);
        return GameMessages.state(GameMessages.board(setup.board(), null),
                List.of(GameMessages.player("p1", "Julia", PlayerColor.RED, at(0, 0), at(0, 0), 2),
                        GameMessages.player("p2", "Anna", PlayerColor.BLUE, at(6, 6), at(6, 6), 2)),
                "p2", phase, "2026-12-14T10:00:30Z", List.of());
    }

    private static GameOverMessage gameOver() {
        GameStats stats = new GameStats(4, 3, 2, 0, List.of());
        return new GameOverMessage(new GameOverMessage.Data(GameOverReason.HOME_REACHED_ALL_TREASURES, "p1",
                List.of(new RankingEntry(1, "p1", "Julia", 35, stats, true, false,
                                new ScoreBreakdown(35, 0)),
                        new RankingEntry(2, "p2", "Anna", 10, stats, true, false,
                                new ScoreBreakdown(10, 0)))));
    }

    /** Logs in as Julia, starts a game and delivers the first state. */
    private void startGame() {
        server.logIn(client, SERVER, JULIA);
        server.sendLobby(true, JULIA, ANNA);
        server.startGame(7, 7);
        server.deliver(state(TurnState.WAITING_FOR_PUSH));
    }

    @Test
    @Tag("F-303")
    void sendsConnectRightAfterServerInfo() {
        client.connect(SERVER, "Julia");

        assertEquals(State.CONNECTING, client.stateProperty().get());
        assertEquals(SERVER, server.server());
        assertTrue(server.sent().isEmpty());

        server.sendServerInfo();

        ConnectMessage connect = assertInstanceOf(ConnectMessage.class, server.lastSent());
        assertEquals("Julia", connect.data().username());
        assertNull(connect.data().identifierToken());
        assertEquals(State.LOGGING_IN, client.stateProperty().get());
    }

    @Test
    @Tag("F-303")
    void entersTheLobbyWithTheAcknowledgedPlayer() {
        client.connect(SERVER, "Julia");
        server.sendServerInfo();

        server.acceptLogin("p1", "Julia", PlayerColor.RED, true);

        assertEquals(State.IN_LOBBY, client.stateProperty().get());
        assertEquals("p1", client.ownPlayerId());
        assertEquals(PlayerColor.RED, client.loginProperty().get().playerColor());
        assertEquals("token-p1", client.loginProperty().get().identifierToken());
        assertEquals("", client.errorMessageProperty().get());
    }

    @Test
    void rejectsAnInvalidUserNameBeforeConnecting() {
        assertThrows(IllegalArgumentException.class, () -> client.connect(SERVER, ""));
        assertThrows(IllegalArgumentException.class, () -> client.connect(SERVER, "a".repeat(51)));

        assertEquals(0, server.connects());
        assertEquals(State.DISCONNECTED, client.stateProperty().get());
    }

    @Test
    @Tag("F-304")
    void takesThePlayersFromTheLobbyState() {
        server.logIn(client, SERVER, JULIA);

        server.sendLobby(true, JULIA, ANNA);

        assertEquals(List.of(JULIA, ANNA), client.lobbyPlayers());
        assertTrue(client.canStartProperty().get());
    }

    @Test
    void ignoresLobbyStatesBeforeTheLogin() {
        client.connect(SERVER, "Julia");
        server.sendServerInfo();

        server.sendLobby(true, ANNA);

        assertTrue(client.lobbyPlayers().isEmpty());
        assertFalse(client.canStartProperty().get());
    }

    @Test
    @Tag("F-304")
    void updatesTheAiAndConnectionStatusOfAPlayer() {
        server.logIn(client, SERVER, JULIA);
        server.sendLobby(true, JULIA, ANNA);

        server.deliver(new PlayerUpdatedMessage(new PlayerUpdatedMessage.Data("p2", true, null)));
        server.deliver(new PlayerUpdatedMessage(new PlayerUpdatedMessage.Data("p2", null, false)));
        server.deliver(new PlayerUpdatedMessage(new PlayerUpdatedMessage.Data("p9", true, true)));

        LobbyPlayer anna = client.lobbyPlayers().get(1);
        assertTrue(anna.isAiControlled());
        assertFalse(anna.isConnected());
        assertEquals(JULIA, client.lobbyPlayers().get(0));
    }

    @Test
    void removesAPlayerWhoLeftTheLobby() {
        server.logIn(client, SERVER, JULIA);
        server.sendLobby(true, JULIA, ANNA);

        server.deliver(new PlayerDisconnectedMessage(
                new PlayerDisconnectedMessage.Data("p2", PlayerDisconnectedReason.LEFT)));

        assertEquals(List.of(JULIA), client.lobbyPlayers());
    }

    @Test
    @Tag("F-304")
    void sendsStartGameFromTheLobby() {
        server.logIn(client, SERVER, JULIA);

        assertTrue(client.startGame());

        assertInstanceOf(StartGameMessage.class, server.lastSent());
    }

    @Test
    void sendsNoStartGameOutsideTheLobby() {
        assertFalse(client.startGame());

        client.connect(SERVER, "Julia");
        server.sendServerInfo();
        assertFalse(client.startGame());

        assertFalse(server.sent().stream().anyMatch(StartGameMessage.class::isInstance));
    }

    @Test
    @Tag("F-304")
    void entersTheGameWithGameStarted() {
        server.logIn(client, SERVER, JULIA);

        server.startGame(9, 11);

        assertEquals(State.IN_GAME, client.stateProperty().get());
        assertEquals(9, client.gameStartProperty().get().rows());
        assertEquals(11, client.gameStartProperty().get().cols());
    }

    @Test
    @Tag("F-305")
    void keepsTheStateTheTargetAndTheResultOfTheGame() {
        startGame();
        GameStateUpdateMessage update = state(TurnState.WAITING_FOR_MOVE);

        server.deliver(update);
        server.sendNextTreasure(5, 2);

        assertEquals(update.data(), client.gameStateProperty().get());
        assertEquals(5, client.nextTreasureProperty().get().treasureId());
        assertNull(client.gameOverProperty().get());

        server.deliver(gameOver());

        assertEquals("p1", client.gameOverProperty().get().winnerPlayerId());
        assertEquals(State.IN_GAME, client.stateProperty().get());
    }

    @Test
    void ignoresGameMessagesBeforeTheGame() {
        server.logIn(client, SERVER, JULIA);

        server.deliver(state(TurnState.WAITING_FOR_PUSH));
        server.sendNextTreasure(5, 2);
        server.deliver(gameOver());

        assertNull(client.gameStateProperty().get());
        assertNull(client.nextTreasureProperty().get());
        assertNull(client.gameOverProperty().get());
    }

    @Test
    void startsEveryGameWithoutTheStateOfTheGameBefore() {
        startGame();
        server.sendNextTreasure(5, 2);
        server.deliver(gameOver());

        server.startGame(7, 7);

        assertNull(client.gameStateProperty().get());
        assertNull(client.nextTreasureProperty().get());
        assertNull(client.gameOverProperty().get());
    }

    @Test
    @Tag("F-306")
    void sendsTheMovesOfTheOwnPlayer() {
        startGame();

        assertTrue(client.pushTile(PUSH));
        assertEquals(PUSH, assertInstanceOf(PushTileMessage.class, server.lastSent()).data());

        assertTrue(client.moveFigure(at(2, 3)));
        assertEquals(at(2, 3), assertInstanceOf(MoveFigureMessage.class, server.lastSent())
                .data().targetCoordinates());

        assertTrue(client.passMove());
        assertInstanceOf(PassMoveMessage.class, server.lastSent());
    }

    @Test
    @Tag("F-308")
    void clearsTheLastErrorWithTheNextMove() {
        startGame();
        client.pushTile(PUSH);
        server.sendError(ErrorCode.INVALID_PUSH, "PUSH_TILE");

        assertEquals(ErrorTexts.forCode(ErrorCode.INVALID_PUSH),
                client.errorMessageProperty().get());
        assertEquals(State.IN_GAME, client.stateProperty().get());

        client.pushTile(PUSH);

        assertEquals("", client.errorMessageProperty().get());
    }

    @Test
    void sendsNoMovesOutsideARunningGame() {
        assertFalse(client.pushTile(PUSH));

        server.logIn(client, SERVER, JULIA);
        assertFalse(client.passMove());

        server.startGame(7, 7);
        server.deliver(gameOver());
        assertFalse(client.moveFigure(at(0, 0)));

        assertFalse(server.sent().stream().anyMatch(message -> message instanceof PushTileMessage
                || message instanceof MoveFigureMessage || message instanceof PassMoveMessage));
    }

    @Test
    void forgetsTheGameWhenLeaving() {
        startGame();
        server.sendNextTreasure(5, 2);

        client.disconnect();

        assertNull(client.gameStartProperty().get());
        assertNull(client.gameStateProperty().get());
        assertNull(client.nextTreasureProperty().get());
        assertFalse(client.passMove());
    }

    @Test
    @Tag("F-305")
    void measuresHowFarTheClockOfTheServerIsAhead() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);
        GameServerClient timed = server.newClient(clock);

        timed.connect(SERVER, "Julia");
        server.sendServerInfo("2026-12-14T10:00:42Z");

        assertEquals(Duration.ofSeconds(42), timed.serverClockOffset());
    }

    @Test
    void trustsTheOwnClockIfTheServerTimeCannotBeRead() {
        client.connect(SERVER, "Julia");
        server.sendServerInfo("soon");

        assertEquals(Duration.ZERO, client.serverClockOffset());
        assertEquals(State.LOGGING_IN, client.stateProperty().get());
    }

    @Test
    @Tag("F-308")
    @Tag("V-16")
    void endsTheAttemptWhenTheLoginIsRejected() {
        client.connect(SERVER, "Julia");
        server.sendServerInfo();

        server.sendError(ErrorCode.USERNAME_TAKEN, "CONNECT");

        assertEquals(State.DISCONNECTED, client.stateProperty().get());
        assertEquals(ErrorTexts.forCode(ErrorCode.USERNAME_TAKEN),
                client.errorMessageProperty().get());
        assertTrue(server.isClosed());
        assertFalse(server.sent().stream().anyMatch(DisconnectMessage.class::isInstance));
    }

    @Test
    @Tag("F-308")
    @Tag("V-15")
    void keepsTheLobbyWhenTheStartIsRejected() {
        server.logIn(client, SERVER, JULIA);
        client.startGame();

        server.sendError(ErrorCode.INVALID_CONFIG, "START_GAME");

        assertEquals(State.IN_LOBBY, client.stateProperty().get());
        assertEquals(ErrorTexts.forCode(ErrorCode.INVALID_CONFIG),
                client.errorMessageProperty().get());

        client.startGame();
        assertEquals("", client.errorMessageProperty().get());
    }

    @Test
    @Tag("F-308")
    void reportsAServerThatCannotBeReached() {
        server.failNextConnect(new CompletionException(new ConnectException("refused")));

        client.connect(SERVER, "Julia");

        assertEquals(State.DISCONNECTED, client.stateProperty().get());
        assertEquals("Der Server ist nicht erreichbar. Bitte Host und Port prüfen.",
                client.errorMessageProperty().get());
    }

    @Test
    @Tag("F-308")
    void reportsALostConnection() {
        server.logIn(client, SERVER, JULIA);
        server.sendLobby(true, JULIA, ANNA);

        server.closeByServer();

        assertEquals(State.DISCONNECTED, client.stateProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, client.errorMessageProperty().get());
        assertTrue(client.lobbyPlayers().isEmpty());
        assertNull(client.loginProperty().get());
    }

    @Test
    void reportsABrokenConnection() {
        server.logIn(client, SERVER, JULIA);

        server.listener().onError(new IOException("reset"));

        assertEquals(State.DISCONNECTED, client.stateProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, client.errorMessageProperty().get());
    }

    @Test
    void leavesWithDisconnectAndWithoutError() {
        server.logIn(client, SERVER, JULIA);

        client.disconnect();

        assertInstanceOf(DisconnectMessage.class, server.lastSent());
        assertTrue(server.isClosed());
        assertEquals(State.DISCONNECTED, client.stateProperty().get());
        assertEquals("", client.errorMessageProperty().get());
        assertTrue(client.lobbyPlayers().isEmpty());
    }

    @Test
    void ignoresEventsOfAReplacedConnection() {
        client.connect(SERVER, "Julia");
        ServerConnection.Listener old = server.listener();

        server.logIn(client, SERVER, JULIA);
        old.onClose(1000, "old");
        old.onMessage(new PlayerDisconnectedMessage(
                new PlayerDisconnectedMessage.Data("p1", PlayerDisconnectedReason.LEFT)));

        assertEquals(State.IN_LOBBY, client.stateProperty().get());
        assertEquals(List.of(JULIA), client.lobbyPlayers());
        assertEquals("", client.errorMessageProperty().get());
    }

    @Test
    void closesAConnectionThatOpensAfterLeaving() {
        AtomicBoolean closed = new AtomicBoolean();
        ServerConnection late = new ServerConnection() {
            @Override
            public void send(Message message) {
            }

            @Override
            public void close() {
                closed.set(true);
            }
        };
        client.connect(SERVER, "Julia");
        ServerConnection.Listener attempt = server.listener();
        client.disconnect();

        attempt.onOpen(late);

        assertTrue(closed.get());
        assertEquals(State.DISCONNECTED, client.stateProperty().get());
    }

    @Test
    void passesEveryMessageToTheListeners() {
        List<Message> seen = new ArrayList<>();
        Consumer<Message> listener = seen::add;
        client.addMessageListener(listener);
        server.logIn(client, SERVER, JULIA);

        assertEquals(3, seen.size());
        assertInstanceOf(LobbyStateMessage.class, seen.get(2));

        client.removeMessageListener(listener);
        server.sendLobby(true, JULIA, ANNA);
        assertEquals(3, seen.size());
    }
}
