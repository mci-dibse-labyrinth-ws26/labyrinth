package edu.mci.labyrinth.client.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.Position;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-306")
@Tag("NF-07")
class BoardCursorTest {

    private final BoardCursor cursor = new BoardCursor(7, 7);

    @Test
    void isNotPlacedBeforeTheFirstKey() {
        assertEquals(Optional.empty(), cursor.position());
        assertThrows(IllegalStateException.class, () -> cursor.move(Direction.UP));
    }

    @Test
    void startsOnTheFirstHighlightedField() {
        cursor.placeAtStart(Set.of(new Position(4, 1), new Position(2, 5), new Position(2, 3)),
                List.of(new Position(-1, 1)));

        assertEquals(Optional.of(new Position(2, 3)), cursor.position());
    }

    @Test
    void startsOnTheFirstArrowThatCanBeChosen() {
        cursor.placeAtStart(Set.of(), List.of(new Position(3, -1), new Position(-1, 5)));

        assertEquals(Optional.of(new Position(-1, 5)), cursor.position());
    }

    @Test
    void startsInTheMiddleWhenNothingCanBeChosen() {
        cursor.placeAtStart(Set.of(), List.of());

        assertEquals(Optional.of(new Position(3, 3)), cursor.position());
    }

    @Test
    void movesOverTheBoardOntoTheArrowsAroundIt() {
        cursor.place(new Position(0, 1));

        assertTrue(cursor.move(Direction.UP));
        assertEquals(Optional.of(new Position(-1, 1)), cursor.position());
        assertFalse(cursor.move(Direction.UP));
        assertEquals(Optional.of(new Position(-1, 1)), cursor.position());

        cursor.place(new Position(6, 6));
        assertTrue(cursor.move(Direction.RIGHT));
        assertEquals(Optional.of(new Position(6, 7)), cursor.position());
    }

    @Test
    void cannotEnterTheEmptyCornersOfTheRing() {
        cursor.place(new Position(-1, 0));

        assertFalse(cursor.move(Direction.LEFT));
        assertEquals(Optional.of(new Position(-1, 0)), cursor.position());
        assertFalse(cursor.place(new Position(7, 7)));
        assertFalse(cursor.place(new Position(-1, -1)));
    }

    @Test
    void ignoresCellsOutsideTheBoardAndItsRing() {
        cursor.place(new Position(3, 3));

        assertFalse(cursor.place(new Position(8, 3)));
        assertFalse(cursor.place(new Position(3, -2)));
        assertEquals(Optional.of(new Position(3, 3)), cursor.position());
    }

    @Test
    void staysOnTheBoardWhenTheBoardGetsSmaller() {
        cursor.place(new Position(7, 3));

        cursor.resize(3, 3);

        // (3, 3) would be the bottom right corner of the ring.
        assertEquals(Optional.of(new Position(2, 3)), cursor.position());
    }

    @Test
    void rejectsABoardWithoutFields() {
        assertThrows(IllegalArgumentException.class, () -> new BoardCursor(0, 7));
        assertThrows(IllegalArgumentException.class, () -> cursor.resize(7, 0));
    }
}
