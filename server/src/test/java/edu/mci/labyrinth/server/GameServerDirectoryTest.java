package edu.mci.labyrinth.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.server.config.DirectorySettings;
import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.directory.FakeDirectoryServer;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Checks that the game server registers in the directory when it starts and unregisters when
 * it stops, against the stand-in directory (F-101, F-103, F-105).
 */
class GameServerDirectoryTest {

    private FakeDirectoryServer directory;

    @BeforeEach
    void startDirectory() throws IOException {
        directory = FakeDirectoryServer.start();
    }

    @AfterEach
    void stopDirectory() {
        directory.stop();
    }

    private ServerSettings settingsFor(String directoryUrl) {
        return new ServerSettings("Gruppe 6", 9000, directoryUrl, "", 7, 7, 4, 6, 1800, 3, 3,
                false, 60);
    }

    @Test
    @Tag("F-101")
    @Tag("F-103")
    @DisplayName("TF-F101-3 registers on start and unregisters on stop")
    void registersAndUnregisters() throws InterruptedException {
        DirectorySettings withKey = new DirectorySettings(FakeDirectoryServer.API_KEY,
                "10.0.0.5");
        GameServer server = GameServer.start(settingsFor(directory.url()), 0, withKey,
                ServerVersion.current());

        // The first registration runs in the background; wait at most two seconds for it.
        for (int attempt = 0; attempt < 40 && directory.registeredIds().isEmpty(); attempt++) {
            Thread.sleep(50);
        }
        assertEquals(1, directory.registeredIds().size());
        String body = directory.requests().get(0).body();
        assertTrue(body.contains("\"port\":" + server.port()), body);

        server.stop();

        assertTrue(directory.registeredIds().isEmpty());
    }

    @Test
    @Tag("F-105")
    @DisplayName("TF-F105-3 runs without the directory if no team key is set")
    void runsWithoutTeamKey() {
        DirectorySettings withoutKey = new DirectorySettings("", "localhost");
        GameServer server = GameServer.start(settingsFor(directory.url()), 0, withoutKey,
                ServerVersion.current());

        assertTrue(server.port() > 0);
        server.stop();
        assertTrue(directory.requests().isEmpty());
    }

    @Test
    @Tag("F-105")
    @DisplayName("TF-F105-4 starts even if the directory is not reachable")
    void startsWithoutReachableDirectory() {
        String unreachable = directory.url();
        directory.stop();
        DirectorySettings withKey = new DirectorySettings(FakeDirectoryServer.API_KEY,
                "localhost");

        GameServer server = GameServer.start(settingsFor(unreachable), 0, withKey,
                ServerVersion.current());

        assertTrue(server.port() > 0);
        server.stop();
    }
}
