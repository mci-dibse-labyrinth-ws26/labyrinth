package edu.mci.labyrinth.client.ai;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Treasure;
import java.util.Map;
import java.util.Objects;

/**
 * Everything an AI knows about the game when it decides on a move.
 *
 * @param board the board before the push, including the spare tile
 * @param positions positions of all figures on the board, including the own one
 * @param ownColor color of the player the AI plays for
 * @param nextTreasure the treasure to find next, or null if all treasures are found and the
 *     figure has to return to {@code home}
 * @param home start corner of the own figure
 * @param lastPush the previous push, or null before the first push of the game
 */
public record AiGameState(
        Board board,
        Map<PlayerColor, Position> positions,
        PlayerColor ownColor,
        Treasure nextTreasure,
        Position home,
        Push lastPush) {

    /**
     * Checks that all values that are always known are present.
     *
     * @throws NullPointerException if a value other than {@code nextTreasure} or
     *     {@code lastPush} is null
     */
    public AiGameState {
        Objects.requireNonNull(board, "Board must not be null");
        Objects.requireNonNull(positions, "Positions must not be null");
        Objects.requireNonNull(ownColor, "Own color must not be null");
        Objects.requireNonNull(home, "Home must not be null");
        // nextTreasure and lastPush may be null, so they are not checked here.
    }
}
