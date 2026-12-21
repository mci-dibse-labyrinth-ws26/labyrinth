package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.Position;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * Keyboard position on the board view, so a push and a move can be chosen without a mouse
 * (F-306, NF-07).
 *
 * <p>The cursor covers the board and the ring of insertion arrows around it: rows run from
 * {@code -1} to {@code rows} and columns from {@code -1} to {@code cols}. The four corners of
 * the ring hold nothing and cannot be entered. The view moves the cursor with the arrow keys
 * and treats Enter like a click on the cell under the cursor.
 */
final class BoardCursor {

    /** Order in which candidates for the first position are tried: top to bottom, left to right. */
    private static final Comparator<Position> READING_ORDER =
            Comparator.comparingInt(Position::row).thenComparingInt(Position::column);

    private int rows;
    private int cols;
    private Position position;

    /**
     * Creates a cursor that is not yet placed.
     *
     * @param rows number of rows of the board
     * @param cols number of columns of the board
     * @throws IllegalArgumentException if the board has no rows or columns
     */
    BoardCursor(int rows, int cols) {
        resize(rows, cols);
    }

    /**
     * Returns the cell under the cursor.
     *
     * @return the cell, empty before the cursor was placed
     */
    Optional<Position> position() {
        return Optional.ofNullable(position);
    }

    /**
     * Adapts the cursor to a board of another size; a cell outside the new board moves to the
     * nearest cell that exists.
     *
     * @param newRows number of rows of the board
     * @param newCols number of columns of the board
     * @throws IllegalArgumentException if the board has no rows or columns
     */
    void resize(int newRows, int newCols) {
        if (newRows < 1 || newCols < 1) {
            throw new IllegalArgumentException("Board needs at least one row and one column");
        }
        rows = newRows;
        cols = newCols;
        if (position != null) {
            int row = Math.clamp(position.row(), -1, rows);
            int col = Math.clamp(position.column(), -1, cols);
            if (isRingCorner(row, col)) {
                // Leave the corner towards the board.
                row = row < 0 ? 0 : row >= rows ? rows - 1 : row;
            }
            position = new Position(row, col);
        }
    }

    /**
     * Puts the cursor on a cell. Cells outside the board and its ring, and the corners of the
     * ring, are ignored.
     *
     * @param cell the cell
     * @return {@code true} if the cursor is on the cell now
     */
    boolean place(Position cell) {
        Objects.requireNonNull(cell, "Cell");
        if (!isValid(cell.row(), cell.column())) {
            return false;
        }
        position = cell;
        return true;
    }

    /**
     * Puts the cursor where the player most likely wants to start: on the first highlighted
     * field, else on the first arrow that can be chosen, else in the middle of the board.
     *
     * @param highlighted reachable fields of the move phase, may be empty
     * @param arrowCells cells of the arrows that can be chosen now, may be empty
     */
    void placeAtStart(Collection<Position> highlighted, Collection<Position> arrowCells) {
        position = highlighted.stream()
                .filter(cell -> cell.row() >= 0 && cell.row() < rows
                        && cell.column() >= 0 && cell.column() < cols)
                .min(READING_ORDER)
                .or(() -> arrowCells.stream()
                        .filter(cell -> isValid(cell.row(), cell.column()))
                        .min(READING_ORDER))
                .orElse(new Position(rows / 2, cols / 2));
    }

    /**
     * Moves the cursor one cell. At the edge of the ring, or in front of one of its corners,
     * the cursor stays where it is.
     *
     * @param direction direction of the arrow key
     * @return {@code true} if the cursor moved
     * @throws IllegalStateException if the cursor was not placed yet
     */
    boolean move(Direction direction) {
        Objects.requireNonNull(direction, "Direction");
        if (position == null) {
            throw new IllegalStateException("Cursor is not placed");
        }
        Position next = position.neighbor(direction);
        if (!isValid(next.row(), next.column())) {
            return false;
        }
        position = next;
        return true;
    }

    private boolean isValid(int row, int col) {
        return row >= -1 && row <= rows && col >= -1 && col <= cols && !isRingCorner(row, col);
    }

    private boolean isRingCorner(int row, int col) {
        return (row == -1 || row == rows) && (col == -1 || col == cols);
    }
}
