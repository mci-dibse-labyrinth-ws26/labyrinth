package edu.mci.labyrinth.server.net;

import java.util.Objects;

/**
 * Signals that an incoming message is not a valid client command (V-01).
 *
 * <p>The server answers with {@code ERROR} and the error code {@code INVALID_COMMAND}.
 */
public final class InvalidCommandException extends Exception {

    /** Version of the serialized form. */
    private static final long serialVersionUID = 1L;

    /**
     * Type of the rejected message, or {@link MessageValidator#UNKNOWN_TYPE}.
     *
     * @serial
     */
    private final String correlationType;

    /**
     * Creates an exception for a rejected message.
     *
     * @param correlationType type of the rejected message, sent back as {@code correlationType}
     * @param message description for the log and the client
     */
    public InvalidCommandException(String correlationType, String message) {
        super(message);
        this.correlationType = Objects.requireNonNull(
                correlationType, "Correlation type must not be null");
    }

    /**
     * Returns the type of the rejected message.
     *
     * @return the type, or {@link MessageValidator#UNKNOWN_TYPE} if it could not be read
     */
    public String correlationType() {
        return correlationType;
    }
}
