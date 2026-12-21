package edu.mci.labyrinth.client.settings;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * Loads and saves the {@link ClientSettings} in {@code client.properties}, so the client starts
 * with the last directory address and user name (Pflichtenheft 12.4).
 *
 * <p>Like {@code server.properties} of the server, the file lies in the working directory, is
 * local to each computer and listed in {@code .gitignore}. A missing file gives empty settings.
 * The values are not checked here: the screens check them like typed input.
 */
public final class ClientSettingsStore {

    /** Name of the settings file in the working directory. */
    public static final String FILE_NAME = "client.properties";

    /** Key of the directory address in the file. */
    static final String DIRECTORY_URL = "directory.url";

    /** Key of the last user name in the file. */
    static final String USERNAME = "username";

    private static final String COMMENT = "Labyrinth-Client, zuletzt verwendete Werte";

    private final Path file;

    /**
     * Creates a store for the given file.
     *
     * @param file path of the properties file; it need not exist yet
     */
    public ClientSettingsStore(Path file) {
        this.file = Objects.requireNonNull(file, "File");
    }

    /**
     * Creates a store for {@value #FILE_NAME} in the working directory.
     *
     * @return the store
     */
    public static ClientSettingsStore inWorkingDirectory() {
        return new ClientSettingsStore(Path.of(FILE_NAME));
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
     * @return the saved settings; {@link ClientSettings#EMPTY} for a missing file
     * @throws UncheckedIOException if the file exists but cannot be read, also if it is not a
     *     valid properties file (for example a broken Unicode escape)
     */
    public ClientSettings load() {
        if (!Files.exists(file)) {
            return ClientSettings.EMPTY;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Settings file " + file + " cannot be read", e);
        } catch (IllegalArgumentException e) {
            // Properties.load reports a malformed Unicode escape this way.
            throw new UncheckedIOException("Settings file " + file + " cannot be read",
                    new IOException(e.getMessage(), e));
        }
        return new ClientSettings(properties.getProperty(DIRECTORY_URL, ""),
                properties.getProperty(USERNAME, ""));
    }

    /**
     * Saves the settings, replacing the file.
     *
     * @param settings the settings to save
     * @throws UncheckedIOException if the file cannot be written
     */
    public void save(ClientSettings settings) {
        Objects.requireNonNull(settings, "Settings");
        Properties properties = new Properties();
        properties.setProperty(DIRECTORY_URL, settings.directoryUrl());
        properties.setProperty(USERNAME, settings.username());
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                properties.store(writer, COMMENT);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Settings file " + file + " cannot be written", e);
        }
    }
}
