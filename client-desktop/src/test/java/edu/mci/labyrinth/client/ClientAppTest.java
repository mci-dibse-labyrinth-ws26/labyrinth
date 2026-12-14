package edu.mci.labyrinth.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.mci.labyrinth.client.directory.DirectoryServerList;
import edu.mci.labyrinth.client.navigation.Screen;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ClientAppTest {

    @Test
    @Tag("M-03")
    void namesTheScreenInTheWindowTitle() {
        assertEquals("Das verrückte Labyrinth – Lobby", ClientApp.windowTitle(Screen.LOBBY));
    }

    @Test
    void opensAtTheMinimumResolution() {
        assertEquals(1280, ClientApp.WIDTH);
        assertEquals(720, ClientApp.HEIGHT);
    }

    @Test
    @Tag("F-105")
    void readsDirectoryAddressFromCommandLine() {
        assertEquals("http://10.0.0.1:8080",
                ClientApp.directoryUrl(Map.of("directory", " http://10.0.0.1:8080 ")));
    }

    @Test
    @Tag("F-105")
    void prefersTheCommandLineOverTheSavedAddress() {
        assertEquals("http://10.0.0.1:8080", ClientApp.directoryUrl(
                Map.of("directory", "http://10.0.0.1:8080"), "http://saved:8080"));
    }

    @Test
    @Tag("F-105")
    void startsWithTheSavedAddress() {
        assertEquals("http://saved:8080", ClientApp.directoryUrl(Map.of(), " http://saved:8080 "));
        assertEquals(DirectoryServerList.DEFAULT_URL, ClientApp.directoryUrl(Map.of(), ""));
        assertEquals(DirectoryServerList.DEFAULT_URL, ClientApp.directoryUrl(Map.of(), null));
    }

    @Test
    @Tag("F-105")
    void usesDefaultDirectoryAddress() {
        assertEquals(DirectoryServerList.DEFAULT_URL, ClientApp.directoryUrl(Map.of()));
        assertEquals(DirectoryServerList.DEFAULT_URL,
                ClientApp.directoryUrl(Map.of("directory", " ")));
    }
}
