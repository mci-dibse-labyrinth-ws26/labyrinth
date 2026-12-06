package edu.mci.labyrinth.server.net;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Objects;

/**
 * Limits how many messages one connection may send (V-17).
 *
 * <p>Works as a token bucket: the bucket holds at most {@value #MAX_MESSAGES_PER_SECOND} tokens
 * and refills evenly at {@value #MAX_MESSAGES_PER_SECOND} tokens per second. Every message takes
 * one token; without a token the message is rejected. Short bursts are therefore allowed, while
 * on average no more than {@value #MAX_MESSAGES_PER_SECOND} messages per second get through.
 *
 * <p>The bucket is counted in nanoseconds of sending time so that no rounding occurs: one token
 * is worth 50 ms, a full bucket one second.
 *
 * <p>Each connection gets its own limiter. The clock is injected (AE-6), so tests can advance
 * time without waiting.
 */
public final class MessageRateLimiter {

    /** Average number of messages per second a connection may send, and the burst size. */
    public static final int MAX_MESSAGES_PER_SECOND = 20;

    private static final long BUCKET_NANOS = Duration.ofSeconds(1).toNanos();
    private static final long NANOS_PER_MESSAGE = BUCKET_NANOS / MAX_MESSAGES_PER_SECOND;

    private final InstantSource clock;
    private long availableNanos;
    private Instant lastRefill;

    /**
     * Creates a limiter with a full bucket.
     *
     * @param clock source of the current time
     */
    public MessageRateLimiter(InstantSource clock) {
        this.clock = Objects.requireNonNull(clock, "Clock must not be null");
        this.availableNanos = BUCKET_NANOS;
        this.lastRefill = clock.instant();
    }

    /**
     * Takes a token for an incoming message if one is available.
     *
     * @return {@code true} if the message may be processed, {@code false} if it exceeds the rate
     */
    public synchronized boolean tryAcquire() {
        refill();
        if (availableNanos < NANOS_PER_MESSAGE) {
            return false;
        }
        availableNanos -= NANOS_PER_MESSAGE;
        return true;
    }

    private void refill() {
        Instant now = clock.instant();
        Duration elapsed = Duration.between(lastRefill, now);
        lastRefill = now;
        if (elapsed.isNegative()) {
            // A clock that jumps back must not add tokens; continue from the new time.
            return;
        }
        availableNanos = Math.min(BUCKET_NANOS, availableNanos + elapsed.toNanos());
    }
}
