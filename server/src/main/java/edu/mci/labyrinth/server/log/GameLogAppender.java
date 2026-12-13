package edu.mci.labyrinth.server.log;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.time.Instant;
import java.util.Objects;

/**
 * Logback appender that passes every log event on to the {@link GameLog} shown in the server
 * window (Pflichtenheft 4.3, 4.4; M-07).
 *
 * <p>Configured in {@code logback.xml}; a threshold filter there decides which levels reach the
 * window (Pflichtenheft 12.4). The appender keeps no state of its own.
 */
public final class GameLogAppender extends AppenderBase<ILoggingEvent> {

    private final GameLog log;

    /**
     * Creates an appender for the shared game log. Called by Logback.
     */
    public GameLogAppender() {
        this(GameLog.shared());
    }

    /**
     * Creates an appender for the given log.
     *
     * @param log the log that receives the entries
     */
    public GameLogAppender(GameLog log) {
        this.log = Objects.requireNonNull(log, "Log must not be null");
    }

    @Override
    protected void append(ILoggingEvent event) {
        log.add(toEntry(event));
    }

    static GameLogEntry toEntry(ILoggingEvent event) {
        String logger = event.getLoggerName();
        String source = logger.substring(logger.lastIndexOf('.') + 1);
        return new GameLogEntry(Instant.ofEpochMilli(event.getTimeStamp()),
                event.getLevel().toString(), source, event.getFormattedMessage());
    }
}
