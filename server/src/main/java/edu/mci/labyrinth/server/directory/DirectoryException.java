package edu.mci.labyrinth.server.directory;

/**
 * The directory server could not be reached or gave an unexpected answer (F-105).
 *
 * <p>The game server never stops because of this exception; it logs it and tries again with the
 * next heartbeat.
 */
public class DirectoryException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message only, for an unexpected HTTP status.
     *
     * @param message what went wrong
     */
    public DirectoryException(String message) {
        super(message);
    }

    /**
     * Creates the exception with its cause, for a network or JSON error.
     *
     * @param message what went wrong
     * @param cause   the original exception
     */
    public DirectoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
