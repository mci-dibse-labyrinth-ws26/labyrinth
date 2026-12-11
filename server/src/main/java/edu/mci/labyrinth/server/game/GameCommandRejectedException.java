package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;

/** A rejected game command and its protocol error code. */
public final class GameCommandRejectedException extends Exception {

    /** The protocol error code associated with the rejected command. */
    private final ErrorCode errorCode;

    /**
     * Creates a rejection.
     * @param errorCode protocol error code
     * @param message explanation of the rejection
     */
    public GameCommandRejectedException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * Returns the protocol error code.
     * @return error code
     */
    public ErrorCode errorCode() {
        return errorCode;
    }
}
