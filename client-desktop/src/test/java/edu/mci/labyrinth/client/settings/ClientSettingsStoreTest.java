package edu.mci.labyrinth.client.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("F-105")
class ClientSettingsStoreTest {

    @TempDir
    Path folder;

    @Test
    void startsEmptyWithoutFile() {
        ClientSettingsStore store = new ClientSettingsStore(folder.resolve("client.properties"));

        assertEquals(ClientSettings.EMPTY, store.load());
    }

    @Test
    void keepsDirectoryAndUserNameUntilTheNextStart() {
        ClientSettingsStore store =
                new ClientSettingsStore(folder.resolve("sub/client.properties"));

        store.save(new ClientSettings("http://10.0.0.1:8080", "Jürgen"));

        assertEquals(new ClientSettings("http://10.0.0.1:8080", "Jürgen"),
                new ClientSettingsStore(store.file()).load());
    }

    @Test
    void readsAFileWrittenByHand() throws IOException {
        Path file = folder.resolve("client.properties");
        Files.write(file, List.of("# by hand", "username = Anna "), StandardCharsets.UTF_8);

        assertEquals(new ClientSettings("", "Anna"), new ClientSettingsStore(file).load());
    }

    @Test
    void reportsAFileThatCannotBeRead() throws IOException {
        Path folderInsteadOfFile = Files.createDirectory(folder.resolve("client.properties"));
        ClientSettingsStore store = new ClientSettingsStore(folderInsteadOfFile);

        assertThrows(UncheckedIOException.class, store::load);
        assertThrows(UncheckedIOException.class, () -> store.save(ClientSettings.EMPTY));
    }

    @Test
    void reportsAFileWithABrokenEscape() throws IOException {
        Path file = folder.resolve("client.properties");
        Files.write(file, List.of("username=\\u12GG"), StandardCharsets.UTF_8);

        assertThrows(UncheckedIOException.class, () -> new ClientSettingsStore(file).load());
    }

    @Test
    void usesTheFileInTheWorkingDirectory() {
        assertEquals(Path.of("client.properties"),
                ClientSettingsStore.inWorkingDirectory().file());
    }

    @Test
    void stripsBlanksAndRejectsMissingValues() {
        assertEquals(new ClientSettings("http://x", "y"), new ClientSettings(" http://x ", " y "));
        assertThrows(NullPointerException.class, () -> new ClientSettings(null, ""));
        assertThrows(NullPointerException.class, () -> new ClientSettings("", null));
    }
}
