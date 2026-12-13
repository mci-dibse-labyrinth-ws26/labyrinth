package edu.mci.labyrinth.protocol.directory;

/**
 * State of a game server as shown in the directory ({@code ServerStatus} in the OpenAPI).
 */
public enum ServerStatus {

    /** Registered, but no heartbeat with a state has arrived yet. */
    UNKNOWN,

    /** Players can join the lobby. */
    LOBBY,

    /** A game is running. */
    RUNNING
}
