package edu.mci.labyrinth.protocol.model;

/**
 * The reasons why a player is permanently out of the game.
 */
public enum PlayerDisconnectedReason {

    /** The player did not reconnect in time. */
    TIMEOUT,

    /** The player left deliberately with {@code DISCONNECT}. */
    LEFT,

    /** The player was excluded because of protocol violations. */
    PROTOCOL_VIOLATION
}
