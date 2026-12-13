package edu.mci.labyrinth.server.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("M-07")
@Tag("F-232")
class GameLogTest {

    private static GameLogEntry entry(String message) {
        return new GameLogEntry(Instant.EPOCH, "INFO", "Test", message);
    }

    @Test
    void keepsEntriesInOrder() {
        GameLog log = new GameLog(10);

        log.add(entry("a"));
        log.add(entry("b"));

        assertEquals(List.of(entry("a"), entry("b")), log.entries());
    }

    @Test
    void dropsOldestEntryWhenFull() {
        GameLog log = new GameLog(2);

        log.add(entry("a"));
        log.add(entry("b"));
        log.add(entry("c"));

        assertEquals(List.of(entry("b"), entry("c")), log.entries());
        assertEquals(2, log.capacity());
    }

    @Test
    void informsListenersUntilRemoved() {
        GameLog log = new GameLog(10);
        List<GameLogEntry> received = new ArrayList<>();
        Consumer<GameLogEntry> listener = received::add;

        log.addListener(listener);
        log.add(entry("a"));
        log.removeListener(listener);
        log.add(entry("b"));

        assertEquals(List.of(entry("a")), received);
    }

    @Test
    void rejectsCapacityBelowOne() {
        assertThrows(IllegalArgumentException.class, () -> new GameLog(0));
    }

    @Test
    void sharedLogIsTheSame() {
        assertSame(GameLog.shared(), GameLog.shared());
        assertEquals(GameLog.DEFAULT_CAPACITY, GameLog.shared().capacity());
    }
}
