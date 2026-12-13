package edu.mci.labyrinth.server.log;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * The most recent entries of the game log, shared between the logging framework and the server
 * window.
 *
 * <p>Logback creates {@link GameLogAppender} itself from {@code logback.xml}, so the appender
 * cannot be handed to the window. Both meet here instead: the appender adds entries to
 * {@link #shared()}, the window subscribes to it. The log keeps at most {@link #capacity()}
 * entries so a long game cannot fill the memory; the complete log goes to a file (phase 4).
 *
 * <p>Entries arrive on any thread. Listeners are called on that thread and must pass the entry
 * to their own thread themselves, for example with {@code Platform.runLater}.
 */
public final class GameLog {

    /** Number of entries kept for a window that opens later. */
    public static final int DEFAULT_CAPACITY = 2000;

    private static final GameLog SHARED = new GameLog(DEFAULT_CAPACITY);

    private final int capacity;
    private final Deque<GameLogEntry> entries = new ArrayDeque<>();
    private final List<Consumer<GameLogEntry>> listeners = new CopyOnWriteArrayList<>();

    /**
     * Creates an empty log.
     *
     * @param capacity largest number of entries kept, at least 1
     * @throws IllegalArgumentException if the capacity is less than 1
     */
    public GameLog(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1, was " + capacity);
        }
        this.capacity = capacity;
    }

    /**
     * Returns the log that {@link GameLogAppender} writes to.
     *
     * @return the log shared by the whole server
     */
    public static GameLog shared() {
        return SHARED;
    }

    /**
     * Returns the largest number of entries kept.
     *
     * @return the capacity
     */
    public int capacity() {
        return capacity;
    }

    /**
     * Adds an entry, drops the oldest one if the log is full and informs all listeners.
     *
     * @param entry the new entry
     */
    public void add(GameLogEntry entry) {
        Objects.requireNonNull(entry, "Entry must not be null");
        synchronized (entries) {
            if (entries.size() == capacity) {
                entries.removeFirst();
            }
            entries.addLast(entry);
        }
        listeners.forEach(listener -> listener.accept(entry));
    }

    /**
     * Returns the kept entries, oldest first.
     *
     * @return a copy of the entries
     */
    public List<GameLogEntry> entries() {
        synchronized (entries) {
            return List.copyOf(entries);
        }
    }

    /**
     * Registers a listener for new entries.
     *
     * @param listener called with every new entry, on the thread that logged it
     */
    public void addListener(Consumer<GameLogEntry> listener) {
        listeners.add(Objects.requireNonNull(listener, "Listener must not be null"));
    }

    /**
     * Removes a listener.
     *
     * @param listener the listener to remove
     */
    public void removeListener(Consumer<GameLogEntry> listener) {
        listeners.remove(listener);
    }
}
