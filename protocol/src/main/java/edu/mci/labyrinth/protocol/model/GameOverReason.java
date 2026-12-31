package edu.mci.labyrinth.protocol.model;

/**
 * The reasons for the end of a game.
 */
public enum GameOverReason {

    /** A player collected all treasures and returned to the home position. */
    HOME_REACHED_ALL_TREASURES,

    /** The game time is over; without a time limit, the game ends after 24 hours. */
    TIME_UP,

    /** Fewer than two players are left in the game. */
    TOO_FEW_PLAYERS
}
