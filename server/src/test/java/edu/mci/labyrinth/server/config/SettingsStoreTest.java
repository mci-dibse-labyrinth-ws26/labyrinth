package edu.mci.labyrinth.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
            "https://directory.example.org", 9, 5, 3, 5, 0, 0, 1, false, 120, -7L);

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
                "http://localhost:8080", 7, 7, 4, 6, 1800, 3, 3, true, 60, null);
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
    @Tag("NF-11")
    void keepsRandomSeedAfterSaving() {
        SettingsStore store = new SettingsStore(folder.resolve("server.properties"));

        store.save(ServerSettings.DEFAULTS);

        assertEquals(null, store.load().seed());
    }

    @Test
    void readsFileWithoutSeedFromEarlierVersion() throws IOException {
        Path file = folder.resolve("server.properties");
        Files.writeString(file, "server.port=9100\n", StandardCharsets.UTF_8);

        ServerSettings settings = new SettingsStore(file).load();

        assertEquals(9100, settings.port());
        assertEquals(null, settings.seed());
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
}
