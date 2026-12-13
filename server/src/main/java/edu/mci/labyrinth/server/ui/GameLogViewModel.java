package edu.mci.labyrinth.server.ui;

import edu.mci.labyrinth.server.log.GameLogEntry;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The lines of the game log shown in the server window (M-07, F-232).
 *
 * <p>Keeps at most {@link #capacity()} lines; older lines are removed, so the list stays fast
 * during long games. Must be used on the JavaFX thread once it is bound to a control.
 */
public final class GameLogViewModel {

    private final int capacity;
    private final ObservableList<GameLogEntry> entries = FXCollections.observableArrayList();

    /**
     * Creates an empty log view.
     *
     * @param capacity largest number of lines kept, at least 1
     * @throws IllegalArgumentException if the capacity is less than 1
     */
    public GameLogViewModel(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1, was " + capacity);
        }
        this.capacity = capacity;
    }

    /**
     * Returns the largest number of lines kept.
     *
     * @return the capacity
     */
    public int capacity() {
        return capacity;
    }

    /**
     * Returns the lines, oldest first.
     *
     * @return the observable lines
     */
    public ObservableList<GameLogEntry> entries() {
        return entries;
    }

    /**
     * Adds lines at the end and removes the oldest ones beyond the capacity.
     *
     * @param newEntries the new lines, oldest first
     */
    public void addAll(List<GameLogEntry> newEntries) {
        entries.addAll(newEntries);
        int excess = entries.size() - capacity;
        if (excess > 0) {
            entries.remove(0, excess);
        }
    }

    /**
     * Adds one line at the end.
     *
     * @param entry the new line
     */
    public void add(GameLogEntry entry) {
        addAll(List.of(entry));
    }
}
