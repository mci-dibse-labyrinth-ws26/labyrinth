package edu.mci.labyrinth.server;

import edu.mci.labyrinth.server.net.TaskScheduler;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Scheduler for tests: tasks run only when the test moves time forward (AE-6).
 */
public final class ManualScheduler implements TaskScheduler {

    private final List<Entry> entries = new ArrayList<>();
    private Duration now = Duration.ZERO;

    @Override
    public ScheduledTask schedule(Runnable task, Duration delay) {
        Entry entry = new Entry(task, now.plus(delay));
        entries.add(entry);
        return () -> entry.cancelled = true;
    }

    /** Moves time forward and runs every task that is due and not cancelled. */
    public void advance(Duration duration) {
        now = now.plus(duration);
        for (Entry entry : List.copyOf(entries)) {
            if (!entry.cancelled && !entry.done && entry.due.compareTo(now) <= 0) {
                entry.done = true;
                entry.task.run();
            }
        }
    }

    /** Number of tasks that are still waiting to run. */
    public long pending() {
        return entries.stream().filter(entry -> !entry.cancelled && !entry.done).count();
    }

    private static final class Entry {
        private final Runnable task;
        private final Duration due;
        private boolean cancelled;
        private boolean done;

        private Entry(Runnable task, Duration due) {
            this.task = task;
            this.due = due;
        }
    }
}
