package edu.mci.labyrinth.server;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

/**
 * Clock for tests that only moves when the test advances it (AE-6).
 */
public final class TestClock implements InstantSource {

    private Instant now;

    /**
     * Creates a clock standing at a fixed start time.
     */
    public TestClock() {
        this(Instant.parse("2026-12-01T10:00:00Z"));
    }

    /**
     * Creates a clock standing at the given time.
     *
     * @param start the time the clock shows until it is advanced
     */
    public TestClock(Instant start) {
        this.now = start;
    }

    @Override
    public synchronized Instant instant() {
        return now;
    }

    /**
     * Moves the clock forward, or backward for a negative duration.
     *
     * @param duration how far to move the clock
     */
    public synchronized void advance(Duration duration) {
        now = now.plus(duration);
    }
}
