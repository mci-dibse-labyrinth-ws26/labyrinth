package edu.mci.labyrinth.client.ai;

/** Decides on a move without sending it. */
public interface AiStrategy {

    /**
     * Chooses a move for the given state.
     *
     * @param state everything the AI knows about the game
     * @return the chosen move
     */
    AiMove decide(AiGameState state);
}
