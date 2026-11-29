
package edu.mci.labyrinth.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PushValidationTest {

    private static Board createPushTestBoard(int rows, int cols) {
        Tile tile = new Tile(
            TileShape.STRAIGHT, 0, false, null, null);

        Tile[][] tiles = new Tile[rows][cols];

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                tiles[row][col] = tile;
            }
        }

        return new Board(rows, cols, tiles, tile);
    }

    @Test
    @Tag("V-05")
    void acceptsValidPushIndices() {
        Board board = createPushTestBoard(7, 7);

        for (Direction direction : Direction.values()) {
            for (int index : new int[]{1, 3, 5}) {
                assertDoesNotThrow(() ->
                    RuleValidator.validatePushIndex(
                        board, index, direction));
            }
        }
    }

    @Test
    @Tag("V-05")
    void rejectsInvalidPushIndices() {
        Board board = createPushTestBoard(7, 7);

        for (Direction direction : Direction.values()) {
            for (int index : new int[]{-1, 0, 2, 4, 6, 7}) {
                assertThrows(InvalidPushException.class, () ->
                    RuleValidator.validatePushIndex(
                        board, index, direction));
            }
        }
    }

    @Test
    @Tag("V-05")
    void validatesRectangularBoardDimensions() {
        Board board = createPushTestBoard(3, 5);

        // Horizontal pushes use row indices.
        assertDoesNotThrow(() ->
            RuleValidator.validatePushIndex(
                board, 1, Direction.RIGHT));

        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushIndex(
                board, 3, Direction.RIGHT));

        // Vertical pushes use column indices.
        assertDoesNotThrow(() ->
            RuleValidator.validatePushIndex(
                board, 3, Direction.DOWN));

        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushIndex(
                board, 5, Direction.DOWN));
    }

    @Test
    @Tag("V-06")
    @Tag("A-08")
    void acceptsPushWithoutPreviousPush() {
        Push next = new Push(3, Direction.RIGHT);

        assertDoesNotThrow(() ->
            RuleValidator.validateReversePush(null, next));
    }

    @Test
    @Tag("V-06")
    @Tag("A-08")
    void rejectsImmediateReversePush() {
        for (Direction direction : Direction.values()) {
            Push previous = new Push(3, direction);
            Push reverse = new Push(3, direction.opposite());

            assertThrows(InvalidPushException.class, () ->
                RuleValidator.validateReversePush(previous, reverse));
        }
    }

    @Test
    @Tag("V-06")
    @Tag("A-08")
    void acceptsNonReversingPushes() {
        Push previous = new Push(3, Direction.RIGHT);

        // Same row, same direction.
        assertDoesNotThrow(() ->
            RuleValidator.validateReversePush(
                previous, new Push(3, Direction.RIGHT)));

        // Different row, opposite direction.
        assertDoesNotThrow(() ->
            RuleValidator.validateReversePush(
                previous, new Push(1, Direction.LEFT)));

        // Different axis.
        assertDoesNotThrow(() ->
            RuleValidator.validateReversePush(
                previous, new Push(3, Direction.UP)));
    }

    @Test
    @Tag("V-07")
    void acceptsValidPushRotations() {
        for (int rotation = 0; rotation <= 3; rotation++) {
            int value = rotation;

            assertDoesNotThrow(() ->
                RuleValidator.validatePushRotation(value));
        }
    }

    @Test
    @Tag("V-07")
    void rejectsInvalidPushRotations() {
        for (int rotation : new int[]{-1, 4, 90}) {
            assertThrows(InvalidPushException.class, () ->
                RuleValidator.validatePushRotation(rotation));
        }
    }

    @Test
    @Tag("V-05")
    void acceptsValidPushPositions() {
        Board board = createPushTestBoard(7, 7);

        assertEquals(new Push(1, Direction.RIGHT),
            RuleValidator.validatePushPosition(
                board, 1, 0, Direction.RIGHT));

        assertEquals(new Push(3, Direction.LEFT),
            RuleValidator.validatePushPosition(
                board, 3, 6, Direction.LEFT));

        assertEquals(new Push(3, Direction.DOWN),
            RuleValidator.validatePushPosition(
                board, 0, 3, Direction.DOWN));

        assertEquals(new Push(3, Direction.UP),
            RuleValidator.validatePushPosition(
                board, 6, 3, Direction.UP));
    }

    @Test
    @Tag("V-05")
    void rejectsWrongPushEdges() {
        Board board = createPushTestBoard(7, 7);

        // RIGHT must start at the left edge.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 1, 6, Direction.RIGHT));

        // LEFT must start at the right edge.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 1, 0, Direction.LEFT));

        // DOWN must start at the top edge.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 6, 3, Direction.DOWN));

        // UP must start at the bottom edge.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 0, 3, Direction.UP));
    }


    @Test
    @Tag("V-05")
    void rejectsInvalidIndicesAtCorrectEdges() {
        Board board = createPushTestBoard(7, 7);

        // RIGHT: correct edge, but even row.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 2, 0, Direction.RIGHT));

        // LEFT: correct edge, but outer row.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 0, 6, Direction.LEFT));

        // DOWN: correct edge, but even column.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 0, 2, Direction.DOWN));

        // UP: correct edge, but outer column.
        assertThrows(InvalidPushException.class, () ->
            RuleValidator.validatePushPosition(
                board, 6, 0, Direction.UP));
    }
}
