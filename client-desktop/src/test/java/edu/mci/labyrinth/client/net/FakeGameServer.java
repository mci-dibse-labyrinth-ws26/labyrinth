package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.protocol.model.Tile;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Stand-in for a game server without network, for tests of the client and the view models.
 * Connecting succeeds at once unless a failure was set; messages are delivered synchronously.
 */
public final class FakeGameServer implements ServerConnector, ServerConnection {

    private final List<Message> sent = new ArrayList<>();
    private ServerConnection.Listener listener;
    private ServerEntry server;
    private Throwable connectFailure;
    private boolean closed = true;
    private int connects;

    /** Creates a client that talks to this server and runs every event at once. */
    public GameServerClient newClient() {
        return new GameServerClient(this, Runnable::run);
    }

    /** Creates a client with the given own clock that talks to this server. */
    public GameServerClient newClient(InstantSource clock) {
        return new GameServerClient(this, Runnable::run, clock);
    }

    @Override
    public CompletableFuture<ServerConnection> connect(ServerEntry target,
            ServerConnection.Listener connectionListener) {
        connects++;
        server = target;
        if (connectFailure != null) {
            Throwable failure = connectFailure;
            connectFailure = null;
            return CompletableFuture.failedFuture(failure);
        }
        listener = connectionListener;
        closed = false;
        connectionListener.onOpen(this);
        return CompletableFuture.completedFuture(this);
    }

    @Override
    public void send(Message message) {
        if (!closed) {
            sent.add(message);
        }
    }

    @Override
    public void close() {
        closed = true;
    }

    public void failNextConnect(Throwable failure) {
        connectFailure = failure;
    }

    public List<Message> sent() {
        return sent;
    }

    public Message lastSent() {
        return sent.isEmpty() ? null : sent.get(sent.size() - 1);
    }

    public boolean isClosed() {
        return closed;
    }

    public int connects() {
        return connects;
    }

    public ServerEntry server() {
        return server;
    }

    public ServerConnection.Listener listener() {
        return listener;
    }

    public void deliver(Message message) {
        listener.onMessage(message);
    }

    public void sendServerInfo() {
        sendServerInfo("2026-12-14T10:00:00Z");
    }

    public void sendServerInfo(String serverTime) {
        deliver(new ServerInfoMessage(new ServerInfoMessage.Data(
                "1.0.0", serverTime, "Willkommen")));
    }

    public void sendNextTreasure(Integer treasureId, String name, int remaining) {
        deliver(new NextTreasureMessage(new NextTreasureMessage.Data(treasureId, name,
                remaining)));
    }

    public void acceptLogin(String playerId, String username, PlayerColor color, boolean admin) {
        deliver(new ConnectAckMessage(new ConnectAckMessage.Data(
                playerId, username, color, admin, "token-" + playerId)));
    }

    public void sendLobby(boolean canStart, LobbyPlayer... players) {
        deliver(new LobbyStateMessage(new LobbyStateMessage.Data(List.of(players), canStart)));
    }

    public void sendError(ErrorCode code, String correlationType) {
        deliver(new ErrorMessage(new ErrorMessage.Data(code, correlationType, "rejected")));
    }

    public void startGame(int rows, int cols) {
        startGame(rows, cols, Instant.now().plusSeconds(1800).toString());
    }

    public void startGame(int rows, int cols, String gameEndTime) {
        Tile spare = new Tile(List.of(Direction.UP, Direction.DOWN), 0, null, null, false);
        deliver(new GameStartedMessage(new GameStartedMessage.Data(rows, cols, gameEndTime,
                spare)));
    }

    public void closeByServer() {
        closed = true;
        listener.onClose(1001, "Server stopped");
    }

    /** Runs the usual login up to the lobby, with the given player as the only one. */
    public void logIn(GameServerClient client, ServerEntry target, LobbyPlayer own) {
        client.connect(target, own.username());
        sendServerInfo();
        acceptLogin(own.playerId(), own.username(), own.playerColor(), own.isAdmin());
        sendLobby(false, own);
    }

    public static LobbyPlayer player(String id, String name, PlayerColor color, boolean admin) {
        return new LobbyPlayer(id, name, color, admin, false, true);
    }
}
