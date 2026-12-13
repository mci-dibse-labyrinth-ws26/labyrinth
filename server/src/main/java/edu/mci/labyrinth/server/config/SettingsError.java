package edu.mci.labyrinth.server.config;

import java.util.Objects;

/**
 * A rejected setting together with the reason (F-202).
 *
 * @param key the rejected setting
 * @param reason why the value was rejected, in German for the server window
 */
public record SettingsError(SettingKey key, String reason) {

    /**
     * Checks that no part is missing.
     *
     * @throws NullPointerException if a part is null
     */
    public SettingsError {
        Objects.requireNonNull(key, "Key must not be null");
        Objects.requireNonNull(reason, "Reason must not be null");
    }

    /**
     * Returns the error as one line for the server window.
     *
     * @return label and reason, for example {@code Port: muss zwischen 1024 und 65535 liegen}
     */
    public String describe() {
        return key.label() + ": " + reason;
    }
}
