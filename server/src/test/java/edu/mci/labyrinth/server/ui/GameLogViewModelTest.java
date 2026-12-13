package edu.mci.labyrinth.server.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.mci.labyrinth.server.log.GameLogEntry;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("M-07")
@Tag("F-232")
class GameLogViewModelTest {

    private static GameLogEntry entry(String message) {
        return new GameLogEntry(Instant.EPOCH, "INFO", "Test", message);
    }

    @Test
    void addsEntriesAtTheEnd() {
        GameLogViewModel viewModel = new GameLogViewModel(5);

        viewModel.addAll(List.of(entry("a"), entry("b")));
        viewModel.add(entry("c"));

        assertEquals(List.of(entry("a"), entry("b"), entry("c")), viewModel.entries());
    }

    @Test
    void removesOldestEntriesBeyondCapacity() {
        GameLogViewModel viewModel = new GameLogViewModel(2);

        viewModel.addAll(List.of(entry("a"), entry("b"), entry("c")));

        assertEquals(List.of(entry("b"), entry("c")), viewModel.entries());
        assertEquals(2, viewModel.capacity());
    }

    @Test
    void rejectsCapacityBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new GameLogViewModel(0));
    }
}
