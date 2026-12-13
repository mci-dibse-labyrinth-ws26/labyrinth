package edu.mci.labyrinth.server.config;

import java.util.List;
import java.util.Optional;

/**
 * Outcome of {@link SettingsValidator#validate(java.util.Map)}: either valid settings or the
 * list of rejected values with their reasons (F-202).
 *
 * @param settings the settings if all values are valid, otherwise empty
 * @param errors the rejected values; empty if the settings are valid
 */
public record ValidationResult(Optional<ServerSettings> settings, List<SettingsError> errors) {

    /**
     * Copies the errors and checks that the result is either valid or has errors.
     *
     * @throws IllegalArgumentException if there are both settings and errors, or neither
     */
    public ValidationResult {
        errors = List.copyOf(errors);
        if (settings.isPresent() == !errors.isEmpty()) {
            throw new IllegalArgumentException("A result has either settings or errors");
        }
    }

    /**
     * Returns whether all values were valid.
     *
     * @return {@code true} if {@link #settings()} is present
     */
    public boolean isValid() {
        return settings.isPresent();
    }
}
