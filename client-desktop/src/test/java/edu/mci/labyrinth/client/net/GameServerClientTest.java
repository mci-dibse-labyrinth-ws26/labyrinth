package edu.mci.labyrinth.client.net;

import static edu.mci.labyrinth.client.net.FakeGameServer.player;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.net.GameServerClient.State;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import java.io.IOException;
import java.net.ConnectException;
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
    private static final StartGameMessage.Data SETTINGS = new StartGameMessage.Data(
            new StartGameMessage.BoardSize(7, 7), 4, 6, 1800, null, 3);

    private final FakeGameServer server = new FakeGameServer();
    private final GameServerClient client = server.newClient();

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
                new PlayerDisconnectedMessage.Data("p2", "DISCONNECTED")));

        assertEquals(List.of(JULIA), client.lobbyPlayers());
    }

    @Test
    @Tag("F-304")
    void sendsStartGameFromTheLobby() {
        server.logIn(client, SERVER, JULIA);

        assertTrue(client.startGame(SETTINGS));

        StartGameMessage start = assertInstanceOf(StartGameMessage.class, server.lastSent());
        assertEquals(SETTINGS, start.data());
    }

    @Test
    void sendsNoStartGameOutsideTheLobby() {
        assertFalse(client.startGame(SETTINGS));

        client.connect(SERVER, "Julia");
        server.sendServerInfo();
        assertFalse(client.startGame(SETTINGS));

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
        client.startGame(SETTINGS);

        server.sendError(ErrorCode.INVALID_CONFIG, "START_GAME");

        assertEquals(State.IN_LOBBY, client.stateProperty().get());
        assertEquals(ErrorTexts.forCode(ErrorCode.INVALID_CONFIG),
                client.errorMessageProperty().get());

        client.startGame(SETTINGS);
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
                new PlayerDisconnectedMessage.Data("p1", "DISCONNECTED")));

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
