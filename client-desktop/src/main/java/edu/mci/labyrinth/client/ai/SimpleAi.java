package edu.mci.labyrinth.client.ai;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.core.Treasure;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Simple AI that tries every allowed push and heads for its next target.
 *
 * <p>It uses no bonuses and ignores what the opponents could do. All options are tried in a
 * fixed order, so the same state always leads to the same decision.
 */
public final class SimpleAi implements AiStrategy {

    /** The spare tile can be inserted in four orientations. */
    private static final int ROTATIONS = 4;

    /** Creates the AI. It has no state of its own. */
    public SimpleAi() {
    }

    @Override
    public AiMove decide(AiGameState state) {
        List<Push> pushes = allowedPushes(state.board(), state.lastPush());

        // Best move found so far. Every real distance is smaller than MAX_VALUE,
        // so the first move that is checked is always remembered.
        AiMove bestMove = null;
        int bestDistance = Integer.MAX_VALUE;

        for (Push push : pushes) {
            for (int rotation = 0; rotation < ROTATIONS; rotation++) {
                // The board is immutable: the push returns a new board, state stays unchanged.
                PushResult result = TilePusher.pushWithPlayers(
                        state.board(), state.positions(), push, rotation, state.lastPush());

                // The push may have moved the own figure and the target.
                Position ownPosition = result.playerPositions().get(state.ownColor());
                Position goal = findGoal(state, result.board());

                // The own field is part of the list, so staying there is checked as well.
                List<Position> fields =
                        PathFinder.reachablePositions(result.board(), ownPosition);

                for (Position field : fields) {
                    if (isOccupied(field, state.ownColor(), result.playerPositions())) {
                        continue;
                    }

                    int currentDistance;
                    if (goal == null) {
                        // The treasure lies on the spare tile: worse than any real distance.
                        currentDistance = state.board().rows() + state.board().cols();
                    } else {
                        currentDistance = distance(field, goal);
                    }

                    // Only a smaller distance wins, so the first of several equal moves stays.
                    if (currentDistance < bestDistance) {
                        bestDistance = currentDistance;
                        bestMove = new AiMove(push, rotation, field);
                    }
                }
            }
        }

        return bestMove;
    }

    /**
     * Lists all pushes the rules allow, always in the same order: first rows, then columns.
     *
     * @param board the board before the push
     * @param lastPush the previous push, or null before the first push of the game
     * @return the allowed pushes without the rotation of the spare tile
     */
    private static List<Push> allowedPushes(Board board, Push lastPush) {
        List<Push> pushes = new ArrayList<>();

        // Only odd rows can be pushed: start at 1 and go on in steps of 2.
        for (int row = 1; row < board.rows(); row += 2) {
            addIfAllowed(pushes, new Push(row, Direction.RIGHT), lastPush);
            addIfAllowed(pushes, new Push(row, Direction.LEFT), lastPush);
        }

        for (int column = 1; column < board.cols(); column += 2) {
            addIfAllowed(pushes, new Push(column, Direction.DOWN), lastPush);
            addIfAllowed(pushes, new Push(column, Direction.UP), lastPush);
        }

        return pushes;
    }

    /** Adds the push unless it would undo the previous push. */
    private static void addIfAllowed(List<Push> pushes, Push push, Push lastPush) {
        if (lastPush != null && lastPush.isReversedBy(push)) {
            return;
        }
        pushes.add(push);
    }

    /**
     * Finds the field the figure has to reach on the board after the push.
     *
     * @param state the state before the push, it names the target
     * @param board the board after the push
     * @return the field of the next treasure, the start corner if all treasures are found, or
     *     null if the treasure lies on the spare tile
     */
    private static Position findGoal(AiGameState state, Board board) {
        Treasure treasure = state.nextTreasure();
        if (treasure == null) {
            return state.home();
        }

        for (int row = 0; row < board.rows(); row++) {
            for (int column = 0; column < board.cols(); column++) {
                Position position = new Position(row, column);
                if (treasure.equals(board.tileAt(position).treasure())) {
                    return position;
                }
            }
        }

        return null;
    }

    /**
     * Checks whether another figure stands on the field, so the own figure must not stop there.
     *
     * @param field the field to check
     * @param ownColor color of the own figure, which does not block itself
     * @param positions positions of all figures after the push
     * @return true if another figure stands on the field
     */
    private static boolean isOccupied(
            Position field, PlayerColor ownColor, Map<PlayerColor, Position> positions) {
        for (PlayerColor color : positions.keySet()) {
            if (color != ownColor && positions.get(color).equals(field)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Counts the rows and columns between two fields without looking at walls (Manhattan
     * distance).
     *
     * @param from the first field
     * @param to the second field
     * @return the distance, 0 if both fields are the same
     */
    private static int distance(Position from, Position to) {
        int rows = to.row() - from.row();
        int columns = to.column() - from.column();
        return Math.abs(rows) + Math.abs(columns);
    }
}
