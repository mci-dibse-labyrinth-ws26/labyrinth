package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.client.model.ServerEntry;
import java.util.concurrent.CompletableFuture;

/**
 * Opens connections to game servers.
 *
 * <p>The application uses {@link WebSocketConnector}; tests use a stand-in that needs no
 * network.
 */
@FunctionalInterface
public interface ServerConnector {

    /**
     * Opens a connection to a game server.
     *
     * <p>{@link ServerConnection.Listener#onOpen} is called before the returned future completes
     * and before the first message arrives.
     *
     * @param server the server to connect to
     * @param listener receives the events of the connection
     * @return completes with the open connection, or exceptionally if the server cannot be
     *     reached or does not accept the connection
     */
    CompletableFuture<ServerConnection> connect(ServerEntry server,
            ServerConnection.Listener listener);
}
