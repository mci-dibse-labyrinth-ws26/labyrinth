package edu.mci.labyrinth.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests saving and loading {@code server.properties} (Pflichtenheft 12.4).
 */
class SettingsStoreTest {

    @TempDir
    private Path folder;

    private static final ServerSettings CUSTOM = new ServerSettings("Testserver", 9100,
            "https://directory.example.org", "", 9, 5, 3, 5, 0, 0, 1, false, 120);

    @Test
    void usesDefaultsWithoutFile() {
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));

        assertEquals(ServerSettings.DEFAULTS, store.load());
    }

    @Test
    @Tag("F-201")
    void loadsSavedSettings() {
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));

        store.save(CUSTOM);

        assertEquals(CUSTOM, new SettingsStore(store.file()).load());
    }

    @Test
    void createsMissingFolders() {
        SettingsStore store = new SettingsStore(folder.resolve("a/b/server.properties"));

        store.save(CUSTOM);

        assertEquals(CUSTOM, store.load());
    }

    @Test
    void keepsUmlautsInName() {
        ServerSettings settings = new ServerSettings("Schätze & Gänge", 9000,
                "http://localhost:8080", "", 7, 7, 4, 6, 1800, 3, 3, true, 60);
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));

        store.save(settings);

        assertEquals("Schätze & Gänge", store.load().serverName());
    }

    @Test
    @Tag("F-202")
    void replacesInvalidValuesByDefaults() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, """
                server.name=Testserver
                server.port=80
                game.rows=8
                game.cols=9
                """, StandardCharsets.UTF_8);

        ServerSettings settings = new SettingsStore(file).load();

        assertEquals("Testserver", settings.serverName());
        assertEquals(ServerSettings.DEFAULTS.port(), settings.port());
        assertEquals(ServerSettings.DEFAULTS.rows(), settings.rows());
        assertEquals(9, settings.cols());
    }

    @Test
    void usesDefaultsIfReplacedValuesStillConflict() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, """
                game.rows=3
                game.cols=3
                game.treasuresPerPlayer=24
                """, StandardCharsets.UTF_8);

        assertEquals(ServerSettings.DEFAULTS, new SettingsStore(file).load());
    }

    @Test
    void ignoresSeedFromEarlierVersion() throws IOException {
        // Earlier versions saved a seed; the setting was removed until AIP6-47.
        Path file = folder.resolve("server.properties");
        Files.writeString(file, "server.port=9100\ngame.seed=42\n", StandardCharsets.UTF_8);

        ServerSettings settings = new SettingsStore(file).load();

        assertEquals(9100, settings.port());
    }

    @Test
    void reportsUnreadableFile() throws IOException {
        Path directory = Files.createDirectory(folder.resolve("server.properties"));

        assertThrows(UncheckedIOException.class, () -> new SettingsStore(directory).load());
    }

    @Test
    void reportsUnwritableFile() throws IOException {
        Path directory = Files.createDirectory(folder.resolve("server.properties"));

        assertThrows(UncheckedIOException.class, () -> new SettingsStore(directory).save(CUSTOM));
    }

    @Test
    void storesInWorkingDirectory() {
        assertEquals(Path.of(SettingsStore.FILE_NAME), SettingsStore.inWorkingDirectory().file());
    }

    @Test
    @Tag("F-101")
    void loadsTeamKeyAndHost() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, "directory.apiKey= secret-key \nserver.host=10.0.0.5\n",
                StandardCharsets.UTF_8);

        DirectorySettings directory = new SettingsStore(file).loadDirectorySettings();

        assertEquals("secret-key", directory.apiKey());
        assertEquals("10.0.0.5", directory.host());
    }

    @Test
    @Tag("F-105")
    void loadsNoTeamKeyWithoutFile() {
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));

        DirectorySettings directory = store.loadDirectorySettings();

        assertFalse(directory.hasApiKey());
        assertEquals(DirectorySettings.defaultHost(), directory.host());
    }

    @Test
    @Tag("F-101")
    void savingTheFormKeepsTheTeamKey() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, "directory.apiKey=secret-key\n", StandardCharsets.UTF_8);
        SettingsStore store = new SettingsStore(file);

        store.save(CUSTOM);

        assertEquals("secret-key", store.loadDirectorySettings().apiKey());
        assertEquals(CUSTOM, store.load());
    }

    @Test
    @Tag("A-45")
    void savesAndLoadsHost() {
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));
        ServerSettings settings = new ServerSettings("Testserver", 9100,
                "https://directory.example.org", "10.0.0.5", 9, 5, 3, 5, 0, 0, 1, false, 120);

        store.save(settings);

        assertEquals("10.0.0.5", store.load().host());
        assertEquals("10.0.0.5", store.loadDirectorySettings().host());
    }

    @Test
    @Tag("A-45")
    void emptyHostReplacesSavedHostByDefault() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, "server.host=10.0.0.5\n", StandardCharsets.UTF_8);
        SettingsStore store = new SettingsStore(file);

        // CUSTOM has an empty host.
        store.save(CUSTOM);

        assertEquals("", store.load().host());
        assertEquals(DirectorySettings.defaultHost(), store.loadDirectorySettings().host());
    }
}
