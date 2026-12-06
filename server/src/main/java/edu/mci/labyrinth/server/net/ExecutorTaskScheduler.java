package edu.mci.labyrinth.server.net;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * {@link TaskScheduler} with real time, backed by one background thread.
 *
 * <p>The thread is a daemon thread, so it never keeps the server process alive on its own.
 */
public final class ExecutorTaskScheduler implements TaskScheduler, AutoCloseable {

    private final ScheduledExecutorService executor =
            Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "labyrinth-scheduler");
                thread.setDaemon(true);
                return thread;
            });

    /**
     * Creates a scheduler with its own background thread.
     */
    public ExecutorTaskScheduler() {
    }

    @Override
    public ScheduledTask schedule(Runnable task, Duration delay) {
        Objects.requireNonNull(task, "Task must not be null");
        ScheduledFuture<?> future =
                executor.schedule(task, delay.toNanos(), TimeUnit.NANOSECONDS);
        return () -> future.cancel(false);
    }

    /**
     * Stops the background thread; tasks that have not run yet are dropped.
     */
    @Override
    public void close() {
        executor.shutdownNow();
    }
}
