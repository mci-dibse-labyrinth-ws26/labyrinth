package edu.mci.labyrinth.client.ai;

import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;

/**
 * Move chosen by an AI.
 *
 * @param push row or column to push and its direction
 * @param rotation rotation of the spare tile from 0 to 3
 * @param target field the figure moves to after the push
 */
public record AiMove(Push push, int rotation, Position target) {
}
