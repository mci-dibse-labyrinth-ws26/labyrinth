package edu.mci.labyrinth.server.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Tests that log events reach the game log of the server window (4.3, M-07).
 */
@Tag("M-07")
@Tag("F-232")
class GameLogAppenderTest {

    private final LoggerContext context = new LoggerContext();
    private final Logger logger =
            context.getLogger("edu.mci.labyrinth.server.net.ConnectionHandler");

    @Test
    void passesEventsToGameLog() {
        GameLog log = new GameLog(10);
        GameLogAppender appender = new GameLogAppender(log);
        appender.setContext(context);
        appender.start();
        logger.addAppender(appender);

        logger.warn("Rejected {} from {}", "PUSH_TILE", "p-1");

        GameLogEntry entry = log.entries().get(0);
        assertEquals("WARN", entry.level());
        assertEquals("ConnectionHandler", entry.source());
        assertEquals("Rejected PUSH_TILE from p-1", entry.message());
    }

    @Test
    void ignoresEventsWhenStopped() {
        GameLog log = new GameLog(10);
        GameLogAppender appender = new GameLogAppender(log);
        appender.setContext(context);
        logger.addAppender(appender);

        logger.info("not started");

        assertEquals(List.of(), log.entries());
    }

    @Test
    void convertsEventWithTime() {
        LoggingEvent event = new LoggingEvent("x", logger, Level.INFO, "Player {} joined",
                null, new Object[] {"Anna"});
        event.setTimeStamp(1_000L);

        GameLogEntry entry = GameLogAppender.toEntry(event);

        assertEquals(Instant.ofEpochMilli(1_000L), entry.time());
        assertEquals("Player Anna joined", entry.message());
    }

    @Test
    void defaultAppenderWritesToSharedLog() {
        GameLogAppender appender = new GameLogAppender();
        appender.setContext(context);
        appender.start();
        logger.addAppender(appender);

        logger.info("shared test entry");

        assertTrue(GameLog.shared().entries().stream()
                .anyMatch(entry -> entry.message().equals("shared test entry")));
    }

    @Test
    void formatsEntryLikeConsole() {
        Instant time = Instant.parse("2026-12-08T16:46:16.123Z");
        String clock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
                .withZone(ZoneId.systemDefault()).format(time);

        GameLogEntry entry = new GameLogEntry(time, "INFO", "Lobby", "Anna joined");

        assertEquals(clock + " INFO  Lobby - Anna joined", entry.format());
    }
}
