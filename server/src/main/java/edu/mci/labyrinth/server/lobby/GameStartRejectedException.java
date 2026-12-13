package edu.mci.labyrinth.server.lobby;

import java.util.Objects;

/**
 * Signals that a game start was rejected.
 */
public final class GameStartRejectedException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * Reasons why a game start may be rejected.
     */
    public enum Reason {
        /** The requesting player is not the admin (V-13). */
        NOT_ADMIN,

        /** Not enough players are present (V-14). */
        NOT_ENOUGH_PLAYERS,

        /** A game is already running. */
        GAME_ALREADY_STARTED
    }

    /** The reason why the game start was rejected. */
    private final Reason reason;

    /**
     * Creates an exception for a rejected game start.
     *
     * @param reason why the game start was rejected
     * @param message description of the rejection
     */
    public GameStartRejectedException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason);
    }

    /**
     * Returns the reason for the rejection.
     *
     * @return the rejection reason
     */
    public Reason reason() {
        return reason;
    }
}
