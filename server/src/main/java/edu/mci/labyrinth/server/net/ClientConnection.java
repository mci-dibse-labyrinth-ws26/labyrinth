package edu.mci.labyrinth.server.net;

/**
 * One open WebSocket connection, as seen by the {@link ConnectionHandler}.
 *
 * <p>Hides the WebSocket library, so the connection logic can be tested without a network.
 */
public interface ClientConnection {

    /** Close status for a regular end of the connection. */
    int NORMAL_CLOSURE = 1000;

    /** Close status for a client that broke the protocol rules. */
    int POLICY_VIOLATION = 1008;

    /**
     * Returns an identifier that stays the same for the whole connection.
     *
     * @return the connection identifier
     */
    String id();

    /**
     * Sends a text message to the client.
     *
     * @param text the JSON text to send
     */
    void send(String text);

    /**
     * Closes the connection.
     *
     * @param status WebSocket close status, for example {@link #NORMAL_CLOSURE}
     * @param reason short description sent to the client
     */
    void close(int status, String reason);
}
