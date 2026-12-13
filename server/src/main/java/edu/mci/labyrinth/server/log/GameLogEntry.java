package edu.mci.labyrinth.server.log;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * One line of the game log shown in the server window (M-07, F-232).
 *
 * @param time when the event happened
 * @param level log level: INFO for game events, WARN for rejected requests and timeouts, ERROR
 *     for unexpected errors (Pflichtenheft 12.4)
 * @param source short name of the class that logged the event
 * @param message the formatted log message
 */
public record GameLogEntry(Instant time, String level, String source, String message) {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault());

    /**
     * Checks that no part is missing.
     *
     * @throws NullPointerException if a part is null
     */
    public GameLogEntry {
        Objects.requireNonNull(time, "Time must not be null");
        Objects.requireNonNull(level, "Level must not be null");
        Objects.requireNonNull(source, "Source must not be null");
        Objects.requireNonNull(message, "Message must not be null");
    }

    /**
     * Returns the entry as one line, in the same layout as the console output.
     *
     * @return time, level, source and message, for example
     *     {@code 17:46:16.123 INFO  ConnectionHandler - Player Anna joined as RED}
     */
    public String format() {
        return TIME_FORMAT.format(time) + " " + String.format("%-5s", level) + " " + source
                + " - " + message;
    }
}
