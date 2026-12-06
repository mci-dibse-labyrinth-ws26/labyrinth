package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.server.TestClock;
import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("V-17")
class MessageRateLimiterTest {

    private final TestClock clock = new TestClock();
    private final MessageRateLimiter limiter = new MessageRateLimiter(clock);

    @Test
    void allowsBurstOfTwentyMessages() {
        assertEquals(20, acquireAll());
    }

    @Test
    void rejectsTwentyFirstMessageInSameMoment() {
        acquireAll();

        assertFalse(limiter.tryAcquire());
    }

    @Test
    void refillsOneTokenEveryFiftyMilliseconds() {
        acquireAll();

        clock.advance(Duration.ofMillis(49));
        assertFalse(limiter.tryAcquire());

        clock.advance(Duration.ofMillis(1));
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void refillsAtMostToTwentyTokens() {
        acquireAll();

        clock.advance(Duration.ofSeconds(10));

        assertEquals(20, acquireAll());
    }

    @Test
    void allowsSteadyTwentyMessagesPerSecond() {
        acquireAll();

        for (int message = 0; message < 200; message++) {
            clock.advance(Duration.ofMillis(50));
            assertTrue(limiter.tryAcquire(), "message " + message);
        }
    }

    @Test
    void limitsFasterSenderToTwentyPerSecondOnAverage() {
        int accepted = 0;

        for (int message = 0; message < 250; message++) {
            if (limiter.tryAcquire()) {
                accepted++;
            }
            clock.advance(Duration.ofMillis(40));
        }

        // 250 messages over 10 s at 25 per second: full bucket of 20 plus 20 per second.
        assertEquals(20 + 10 * 20, accepted, 1);
    }

    @Test
    void clockGoingBackwardsAddsNoTokens() {
        acquireAll();

        clock.advance(Duration.ofSeconds(-5));
        assertFalse(limiter.tryAcquire());

        clock.advance(Duration.ofMillis(50));
        assertTrue(limiter.tryAcquire());
    }

    @Test
    void rejectsMissingClock() {
        assertThrows(NullPointerException.class, () -> new MessageRateLimiter(null));
    }

    private int acquireAll() {
        int accepted = 0;
        while (limiter.tryAcquire()) {
            accepted++;
        }
        return accepted;
    }
}
