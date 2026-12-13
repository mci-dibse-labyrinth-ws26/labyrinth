package edu.mci.labyrinth.server.config;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads and saves the server settings in {@code server.properties}, so the settings form is
 * filled with the last values on the next start.
 *
 * <p>The file is local to each computer and listed in {@code .gitignore}. A missing file gives
 * the defaults. A value that is missing or invalid in the file is replaced by its default and
 * logged as a warning, so a damaged file never stops the server from starting.
 */
public final class SettingsStore {

    /** Name of the settings file in the working directory. */
    public static final String FILE_NAME = "server.properties";

    private static final Logger LOG = LoggerFactory.getLogger(SettingsStore.class);

    private static final String COMMENT = "Labyrinth-Server, Einstellungen";

    private final Path file;

    /**
     * Creates a store for the given file.
     *
     * @param file path of the properties file; it need not exist yet
     */
    public SettingsStore(Path file) {
        this.file = Objects.requireNonNull(file, "File must not be null");
    }

    /**
     * Creates a store for {@value #FILE_NAME} in the working directory.
     *
     * @return the store
     */
    public static SettingsStore inWorkingDirectory() {
        return new SettingsStore(Path.of(FILE_NAME));
    }

    /**
     * Returns the path of the settings file.
     *
     * @return the file path
     */
    public Path file() {
        return file;
    }

    /**
     * Loads the settings.
     *
     * @return the saved settings; defaults for a missing file and for invalid values
     * @throws UncheckedIOException if the file exists but cannot be read
     */
    public ServerSettings load() {
        if (!Files.exists(file)) {
            LOG.info("No {} found, using defaults", file);
            return ServerSettings.DEFAULTS;
        }

        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException("Settings file " + file + " cannot be read", exception);
        }

        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        for (SettingKey key : SettingKey.values()) {
            String value = properties.getProperty(key.key());
            if (value != null) {
                values.put(key, value);
            }
        }

        ValidationResult result = SettingsValidator.validate(values);
        if (result.isValid()) {
            return result.settings().orElseThrow();
        }

        // Fall back to the default for every rejected value, keep the others.
        Map<SettingKey, String> defaults = ServerSettings.DEFAULTS.toValues();
        for (SettingsError error : result.errors()) {
            LOG.warn("Invalid value in {}: {}; using default {}", file, error.describe(),
                    defaults.get(error.key()));
            values.put(error.key(), defaults.get(error.key()));
        }
        return SettingsValidator.validate(values).settings().orElse(ServerSettings.DEFAULTS);
    }

    /**
     * Saves the settings, replacing the file.
     *
     * @param settings the settings to save
     * @throws UncheckedIOException if the file cannot be written
     */
    public void save(ServerSettings settings) {
        Properties properties = new Properties();
        Map<SettingKey, String> values = new EnumMap<>(settings.toValues());
        values.forEach((key, value) -> properties.setProperty(key.key(), value));

        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                properties.store(writer, COMMENT);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Settings file " + file + " cannot be written",
                    exception);
        }
        LOG.info("Settings saved to {}", file);
    }
}
