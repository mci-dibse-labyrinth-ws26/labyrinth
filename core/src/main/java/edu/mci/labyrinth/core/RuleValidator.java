package edu.mci.labyrinth.core;

import java.util.Map;
import java.util.Objects;

/**
 * Checks of the server's check catalog that belong to the game core (Pflichtenheft 6.5).
 *
 * <p>The checks are kept apart from the game logic (Pflichtenheft 4.4), so each one can be
 * tested on its own with full branch coverage.
 */
public final class RuleValidator {

    /** Start corners never hold a treasure (A-04). */
    private static final int START_CORNERS = 4;

    private RuleValidator() {
    }

    /**
     * Checks that a game configuration lies within the allowed limits (V-15).
     *
     * <p>The number of players is the actual number taking part when the game starts (A-36).
     *
     * @param rows number of rows, odd and between 3 and 15 (A-01)
     * @param cols number of columns, odd and between 3 and 15 (A-01)
     * @param playerCount number of players taking part, between 2 and 4
     * @param treasuresPerPlayer number of treasure cards per player, at least 1 (A-04)
     * @throws InvalidConfigException if a value is outside the allowed limits
     */
    public static void validateConfig(int rows, int cols, int playerCount, int treasuresPerPlayer) {
        requireValidBoardSize("rows", rows);
        requireValidBoardSize("cols", cols);

        if (playerCount < GameConfig.MIN_PLAYERS || playerCount > GameConfig.MAX_PLAYERS) {
            throw new InvalidConfigException("playerCount must be between "
                    + GameConfig.MIN_PLAYERS + " and " + GameConfig.MAX_PLAYERS
                    + ", was " + playerCount);
        }

        if (treasuresPerPlayer < 1) {
            throw new InvalidConfigException(
                    "treasuresPerPlayer must be at least 1, was " + treasuresPerPlayer);
        }

        long totalTreasures = (long) playerCount * treasuresPerPlayer;

        if (totalTreasures > GameConfig.MAX_TREASURES) {
            throw new InvalidConfigException("playerCount * treasuresPerPlayer must not exceed "
                    + GameConfig.MAX_TREASURES + ", was " + totalTreasures);
        }

        // All tiles including the spare tile, except the start corners: rows * cols - 3.
        int treasureTiles = rows * cols + 1 - START_CORNERS;

        if (totalTreasures > treasureTiles) {
            throw new InvalidConfigException("playerCount * treasuresPerPlayer must not exceed "
                    + "rows * cols - 3 = " + treasureTiles + ", was " + totalTreasures);
        }
    }

    /**
     * Validates the complete game-start configuration (V-15, A-36).
     *
     * @param rows number of board rows
     * @param cols number of board columns
     * @param playerCount actual number of participating players
     * @param treasuresPerPlayer number of treasures per player
     * @param maxPlayers maximum number of players
     * @param gameDurationInSeconds game duration, 0 for unlimited
     * @param bonusSpawnInterval rounds between bonus spawns, 0 to disable
     * @throws InvalidConfigException if a value is outside the allowed limits
     */
    public static void validateConfig(
        int rows,
        int cols,
        int playerCount,
        int treasuresPerPlayer,
        int maxPlayers,
        int gameDurationInSeconds,
        int bonusSpawnInterval) {

        validateConfig(rows, cols, playerCount, treasuresPerPlayer);

        if (maxPlayers < GameConfig.MIN_PLAYERS
            || maxPlayers > GameConfig.MAX_PLAYERS) {
            throw new InvalidConfigException(
                "maxPlayers must be between 2 and 4");
        }

        if (playerCount > maxPlayers) {
            throw new InvalidConfigException(
                "Player count must not exceed maxPlayers");
        }

        if (gameDurationInSeconds != 0
            && (gameDurationInSeconds < GameConfig.MIN_GAME_DURATION
            || gameDurationInSeconds > GameConfig.MAX_GAME_DURATION)) {
            throw new InvalidConfigException(
                "Game duration must be 0 or between "
                    + GameConfig.MIN_GAME_DURATION + " and "
                    + GameConfig.MAX_GAME_DURATION + " seconds");
        }

        if (bonusSpawnInterval < 0
            || bonusSpawnInterval > GameConfig.MAX_BONUS_SPAWN_INTERVAL) {
            throw new InvalidConfigException(
                "Bonus spawn interval must be between 0 and "
                    + GameConfig.MAX_BONUS_SPAWN_INTERVAL);
        }
    }

    /**
     * Checks that a figure may move to the target field and returns the steps it takes.
     *
     * <p>The target must lie on the board and be reachable over connected tiles (V-08), and no
     * other figure may stand on it (V-09). Staying on the own field is allowed (A-10), and the
     * path may pass fields occupied by other figures (A-12). The steps are the length of the
     * shortest path (A-11).
     *
     * @param board the board after the push
     * @param playerPositions positions of all figures still on the board
     * @param player the player who moves
     * @param target the requested target field
     * @return number of steps from the current field to the target
     * @throws TargetUnreachableException if the target is outside the board or not reachable
     * @throws PositionOccupiedException if another figure stands on the target
     * @throws IllegalArgumentException if {@code player} has no position
     */
    public static int validateMoveTarget(Board board, Map<PlayerColor, Position> playerPositions,
            PlayerColor player, Position target) {
        Objects.requireNonNull(board, "Board must not be null");
        Objects.requireNonNull(playerPositions, "Player positions must not be null");
        Objects.requireNonNull(player, "Player must not be null");
        Objects.requireNonNull(target, "Target must not be null");

        Position start = playerPositions.get(player);
        if (start == null) {
            throw new IllegalArgumentException("Player " + player + " has no position");
        }

        if (!board.contains(target)) {
            throw new TargetUnreachableException("Target " + target + " is outside the board");
        }

        Integer steps = PathFinder.distancesFrom(board, start).get(target);
        if (steps == null) {
            throw new TargetUnreachableException(
                    "Target " + target + " cannot be reached from " + start);
        }

        for (Map.Entry<PlayerColor, Position> figure : playerPositions.entrySet()) {
            if (figure.getKey() != player && figure.getValue().equals(target)) {
                throw new PositionOccupiedException(
                        "Target " + target + " is occupied by " + figure.getKey());
            }
        }

        return steps;
    }

    private static void requireValidBoardSize(String name, int size) {
        if (!GameConfig.isValidBoardSize(size)) {
            throw new InvalidConfigException(name + " must be odd and between "
                    + GameConfig.MIN_BOARD_SIZE + " and " + GameConfig.MAX_BOARD_SIZE
                    + ", was " + size);
        }
    }

    /**
     * Validates whether a row or column can be pushed (V-05).
     *
     * Normal pushes are only allowed on odd indices
     * inside the board boundaries.
     *
     * @param board the current game board
     * @param index the row or column index to push
     * @param direction the pushing direction
     * @throws IllegalArgumentException if the push index is invalid
     */
    public static void validatePushIndex(
        Board board, int index, Direction direction) {

        java.util.Objects.requireNonNull(board, "Board must not be null");
        java.util.Objects.requireNonNull(direction, "Direction must not be null");

        int size = switch (direction) {
            case LEFT, RIGHT -> board.rows();
            case UP, DOWN -> board.cols();
        };

        if (index <= 0 || index >= size - 1 || index % 2 == 0) {
            throw new InvalidPushException(
                "Invalid push index: " + index);
        }
    }


    /**
     * Validates the insertion position of a PUSH_TILE request (V-05).
     *
     * @param board the current board
     * @param rowIndex insertion row from the request
     * @param columnIndex insertion column from the request
     * @param direction the push direction
     * @return the validated push
     * @throws IllegalArgumentException if the insertion position is invalid
     * @throws NullPointerException if board or direction is null
     */
    public static Push validatePushPosition(
        Board board,
        int rowIndex,
        int columnIndex,
        Direction direction) {

        Objects.requireNonNull(board, "Board must not be null");
        Objects.requireNonNull(direction, "Direction must not be null");

        int index = switch (direction) {
            case RIGHT -> {
                if (columnIndex != 0) {
                    throw new InvalidPushException(
                        "RIGHT must start at the left edge");
                }
                yield rowIndex;
            }

            case LEFT -> {
                if (columnIndex != board.cols() - 1) {
                    throw new InvalidPushException(
                        "LEFT must start at the right edge");
                }
                yield rowIndex;
            }

            case DOWN -> {
                if (rowIndex != 0) {
                    throw new InvalidPushException(
                        "DOWN must start at the top edge");
                }
                yield columnIndex;
            }

            case UP -> {
                if (rowIndex != board.rows() - 1) {
                    throw new InvalidPushException(
                        "UP must start at the bottom edge");
                }
                yield columnIndex;
            }
        };

        // Existing validation for odd indices and board boundaries.
        validatePushIndex(board, index, direction);

        return new Push(index, direction);
    }

    /**
     * Validates that a push does not reverse the previous push (V-06).
     *
     * <p>The opposite direction on the same row or column
     * is forbidden for the next push.</p>
     *
     * @param previousPush the previous push, or null if none exists
     * @param nextPush the proposed push
     * @throws IllegalArgumentException if the push reverses the previous one
     * @throws NullPointerException if nextPush is null
     */
    public static void validateReversePush(
        Push previousPush, Push nextPush) {

        java.util.Objects.requireNonNull(
            nextPush, "Next push must not be null");

        if (previousPush != null && previousPush.isReversedBy(nextPush)) {
            throw new InvalidPushException(
                "Reversing the previous push is forbidden");
        }
    }

    /**
     * Validates the absolute tile rotation (V-07).
     *
     * @param rotation the absolute orientation in clockwise quarter-turns
     * @throws IllegalArgumentException if rotation is outside 0 to 3
     */
    public static void validatePushRotation(int rotation) {
        if (rotation < 0 || rotation > 3) {
            throw new InvalidPushException(
                "Push rotation must be between 0 and 3");
        }
    }
}
