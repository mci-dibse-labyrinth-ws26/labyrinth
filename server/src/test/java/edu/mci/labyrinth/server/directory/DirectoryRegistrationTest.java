package edu.mci.labyrinth.server.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.server.lobby.Lobby;
import edu.mci.labyrinth.server.lobby.LoginRejectedException;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DirectoryRegistrationTest {

    private FakeDirectoryServer directory;
    private Lobby lobby;
    private DirectoryRegistration registration;

    @BeforeEach
    void startDirectory() throws IOException {
        directory = FakeDirectoryServer.start();
        lobby = new Lobby(4);
        registration = registrationFor(directory.url());
    }

    @AfterEach
    void stopAll() {
        registration.stop();
        directory.stop();
    }

    private DirectoryRegistration registrationFor(String url) {
        DirectoryClient client = new DirectoryClient(url, FakeDirectoryServer.API_KEY);
        return new DirectoryRegistration(client, lobby, "Gruppe 6", "10.0.0.5", 9000);
    }

    @Test
    @Tag("F-101")
    @DisplayName("TF-F101-2 registers with the first heartbeat and remembers the id")
    void registersFirst() {
        registration.sendHeartbeat();

        assertEquals("srv-1", registration.serverId());
        assertEquals("{\"name\":\"Gruppe 6\",\"host\":\"10.0.0.5\",\"port\":9000,"
                + "\"maxPlayers\":4}", directory.requests().get(0).body());
    }

    @Test
    @Tag("F-102")
    @DisplayName("TF-F102-5 sends the state right after registering, so it is never UNKNOWN for 10 s")
    void sendsStateRightAfterRegistering() {
        registration.sendHeartbeat();

        List<FakeDirectoryServer.Request> requests = directory.requests();
        assertEquals(2, requests.size());
        assertEquals("POST", requests.get(0).method());
        assertEquals("PUT", requests.get(1).method());
        assertEquals("/api/servers/srv-1/heartbeat", requests.get(1).path());
        assertEquals("{\"status\":\"LOBBY\",\"currentPlayers\":0,\"maxPlayers\":4}",
                requests.get(1).body());
    }

    @Test
    @Tag("F-102")
    @DisplayName("TF-F102-3 sends state and players of the lobby")
    void sendsLobbyState() throws LoginRejectedException {
        registration.sendHeartbeat();
        lobby.join("Anna");
        lobby.join("Ben");

        registration.sendHeartbeat();
        lobby.setGameRunning(true);
        registration.sendHeartbeat();

        List<FakeDirectoryServer.Request> requests = directory.requests();
        // requests 0 and 1: registration and the heartbeat right after it
        assertEquals("{\"status\":\"LOBBY\",\"currentPlayers\":2,\"maxPlayers\":4}",
                requests.get(2).body());
        assertEquals("{\"status\":\"RUNNING\",\"currentPlayers\":2,\"maxPlayers\":4}",
                requests.get(3).body());
    }

    @Test
    @Tag("F-102")
    @DisplayName("TF-F102-4 registers again after 404")
    void registersAgainAfterNotFound() {
        registration.sendHeartbeat();
        directory.forgetAllServers();

        registration.sendHeartbeat();

        assertEquals("srv-2", registration.serverId());
        // requests 0 and 1: first registration and the heartbeat right after it
        List<FakeDirectoryServer.Request> requests = directory.requests();
        assertEquals("PUT", requests.get(2).method());
        assertEquals("POST", requests.get(3).method());
        assertEquals("PUT", requests.get(4).method());
    }

    @Test
    @Tag("F-103")
    @DisplayName("TF-F103-2 unregisters on stop, only once")
    void unregistersOnStop() {
        registration.sendHeartbeat();

        registration.stop();
        registration.stop();

        assertNull(registration.serverId());
        assertTrue(directory.registeredIds().isEmpty());
        int deletes = 0;
        for (FakeDirectoryServer.Request request : directory.requests()) {
            if (request.method().equals("DELETE")) {
                deletes = deletes + 1;
            }
        }
        assertEquals(1, deletes);
    }

    @Test
    @Tag("F-103")
    void stopWithoutRegistrationSendsNothing() {
        registration.stop();

        assertTrue(directory.requests().isEmpty());
    }

    @Test
    @Tag("F-105")
    @DisplayName("TF-F105-2 keeps running while the directory is down and registers later")
    void survivesUnreachableDirectory() throws IOException {
        int port = directory.port();
        directory.stop();

        registration.sendHeartbeat();
        registration.sendHeartbeat();
        assertNull(registration.serverId());

        // The directory comes back on the same port: the next heartbeat registers.
        directory = FakeDirectoryServer.start(port);
        registration.sendHeartbeat();
        assertEquals("srv-1", registration.serverId());
    }

    @Test
    @Tag("F-105")
    void stopKeepsQuietIfTheDirectoryIsGone() {
        registration.sendHeartbeat();
        directory.stop();

        registration.stop();

        assertNull(registration.serverId());
    }

    @Test
    @Tag("F-101")
    @Tag("F-102")
    void startRegistersInTheBackground() throws InterruptedException {
        registration.start();
        registration.start();

        // The first run registers and sends the state at once; wait at most two seconds for it.
        for (int attempt = 0; attempt < 40 && directory.requests().size() < 2; attempt++) {
            Thread.sleep(50);
        }
        assertNotNull(registration.serverId());
        assertEquals(2, directory.requests().size());
    }
}
