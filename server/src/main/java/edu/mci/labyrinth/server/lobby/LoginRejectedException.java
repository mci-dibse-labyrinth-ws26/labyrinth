package edu.mci.labyrinth.server.lobby;

import java.util.Objects;

/**
 * Signals that a player may not join the lobby (V-16, A-26).
 *
 * <p>The WebSocket adapter translates the {@link Reason} into the error code of the protocol.
 */
public final class LoginRejectedException extends Exception {

    /** Version of the serialized form. */
    private static final long serialVersionUID = 1L;

    /**
     * Why a login was rejected.
     */
    public enum Reason {
        /** A game is already running ({@code GAME_ALREADY_STARTED}). */
        GAME_ALREADY_STARTED,
        /** The username breaks the rules of A-26 ({@code INVALID_COMMAND}). */
        INVALID_USERNAME,
        /** All seats are taken ({@code LOBBY_FULL}). */
        LOBBY_FULL,
        /** Another player already uses the name, ignoring case ({@code USERNAME_TAKEN}). */
        USERNAME_TAKEN
    }

    /**
     * Why the login was rejected.
     *
     * @serial
     */
    private final Reason reason;

    /**
     * Creates an exception for a rejected login.
     *
     * @param reason why the login was rejected
     * @param message description for the log and the client
     */
    public LoginRejectedException(Reason reason, String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "Reason must not be null");
    }

    /**
     * Returns why the login was rejected.
     *
     * @return the reason
     */
    public Reason reason() {
        return reason;
    }
}
