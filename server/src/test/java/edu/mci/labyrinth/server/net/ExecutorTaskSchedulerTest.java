package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ExecutorTaskSchedulerTest {

    @Test
    void runsTaskAfterDelay() throws InterruptedException {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            CountDownLatch ran = new CountDownLatch(1);

            scheduler.schedule(ran::countDown, Duration.ofMillis(20));

            assertTrue(ran.await(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void cancelledTaskDoesNotRun() throws InterruptedException {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            CountDownLatch ran = new CountDownLatch(1);

            scheduler.schedule(ran::countDown, Duration.ofMillis(200)).cancel();

            assertFalse(ran.await(500, TimeUnit.MILLISECONDS));
        }
    }

    @Test
    void rejectsMissingTask() {
        try (ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler()) {
            assertThrows(NullPointerException.class,
                    () -> scheduler.schedule(null, Duration.ofSeconds(1)));
        }
    }
}
