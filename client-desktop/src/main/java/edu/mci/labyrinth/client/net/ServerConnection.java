package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.protocol.message.Message;

/**
 * An open connection to a game server, through which the client sends commands (Pflichtenheft
 * 4.1, A-28).
 *
 * <p>Everything the server sends arrives at the {@link Listener} given when the connection was
 * opened.
 */
public interface ServerConnection {

    /**
     * Sends a command to the server. Commands are sent in the order of the calls.
     *
     * <p>After {@link #close()} or after the connection was lost, the command is dropped.
     *
     * @param message the command to send
     * @throws NullPointerException if the message is {@code null}
     * @throws IllegalArgumentException if the message cannot be encoded as JSON
     */
    void send(Message message);

    /**
     * Closes the connection. The listener is not told about a connection closed this way.
     * Closing an already closed connection does nothing.
     */
    void close();

    /**
     * Receives what happens on a connection.
     *
     * <p>The methods are called from network threads. Implementations that change the user
     * interface hand the call over to the JavaFX thread themselves.
     */
    interface Listener {

        /**
         * Called once the connection is open, before any message arrives.
         *
         * @param connection the open connection
         */
        void onOpen(ServerConnection connection);

        /**
         * Called for every message from the server that could be decoded. Messages of an
         * unknown type are not passed on (A-46).
         *
         * @param message the decoded message
         */
        void onMessage(Message message);

        /**
         * Called when the server closed the connection.
         *
         * @param statusCode WebSocket status code sent by the server
         * @param reason reason sent by the server, may be empty
         */
        void onClose(int statusCode, String reason);

        /**
         * Called when the connection broke, for example because the network is gone.
         *
         * @param error the cause
         */
        void onError(Throwable error);
    }
}
