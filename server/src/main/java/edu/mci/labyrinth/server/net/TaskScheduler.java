package edu.mci.labyrinth.server.net;

import java.time.Duration;

/**
 * Runs tasks after a delay, for deadlines such as the 10 seconds for {@code CONNECT} (A-47).
 *
 * <p>The scheduler is injected (AE-6), so tests can move time forward without waiting.
 */
public interface TaskScheduler {

    /**
     * Runs a task once after the given delay.
     *
     * @param task the task to run
     * @param delay how long to wait before running it
     * @return a handle to cancel the task before it runs
     */
    ScheduledTask schedule(Runnable task, Duration delay);

    /**
     * A task waiting to run.
     */
    interface ScheduledTask {

        /**
         * Prevents the task from running if it has not started yet.
         */
        void cancel();
    }
}
