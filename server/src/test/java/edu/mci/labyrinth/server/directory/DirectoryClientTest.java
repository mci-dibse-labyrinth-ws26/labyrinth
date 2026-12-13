package edu.mci.labyrinth.server.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.directory.HeartbeatServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerResponse;
import edu.mci.labyrinth.protocol.directory.ServerStatus;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DirectoryClientTest {

    private static final RegisterServerRequest ARENA =
            new RegisterServerRequest("Arena", "10.0.0.5", 9000, 4);

    private static final HeartbeatServerRequest LOBBY_TWO_PLAYERS =
            new HeartbeatServerRequest(ServerStatus.LOBBY, 2, 4);

    private FakeDirectoryServer directory;
    private DirectoryClient client;

    @BeforeEach
    void startDirectory() throws IOException {
        directory = FakeDirectoryServer.start();
        client = new DirectoryClient(directory.url() + "/", FakeDirectoryServer.API_KEY);
    }

    @AfterEach
    void stopDirectory() {
        directory.stop();
    }

    @Test
    @Tag("F-101")
    @DisplayName("TF-F101 registers with POST, team key and the server data")
    void registers() throws DirectoryException {
        RegisterServerResponse response = client.register(ARENA);

        assertEquals("srv-1", response.serverId());
        assertEquals(10, response.heartbeatIntervalSeconds());
        FakeDirectoryServer.Request request = directory.requests().get(0);
        assertEquals("POST", request.method());
        assertEquals("/api/servers", request.path());
        assertEquals(FakeDirectoryServer.API_KEY, request.apiKey());
        assertEquals("{\"name\":\"Arena\",\"host\":\"10.0.0.5\",\"port\":9000,\"maxPlayers\":4}",
                request.body());
    }

    @Test
    @Tag("F-102")
    @DisplayName("TF-F102 sends the heartbeat with PUT, state and players")
    void sendsHeartbeat() throws DirectoryException {
        String id = client.register(ARENA).serverId();

        assertTrue(client.heartbeat(id, LOBBY_TWO_PLAYERS));

        FakeDirectoryServer.Request request = directory.requests().get(1);
        assertEquals("PUT", request.method());
        assertEquals("/api/servers/" + id + "/heartbeat", request.path());
        assertEquals(FakeDirectoryServer.API_KEY, request.apiKey());
        assertEquals("{\"status\":\"LOBBY\",\"currentPlayers\":2,\"maxPlayers\":4}",
                request.body());
    }

    @Test
    @Tag("F-102")
    @DisplayName("TF-F102-2 reports 404 of the heartbeat as unknown server")
    void reportsUnknownServer() throws DirectoryException {
        assertFalse(client.heartbeat("srv-unknown", LOBBY_TWO_PLAYERS));
    }

    @Test
    @Tag("F-103")
    @DisplayName("TF-F103 unregisters with DELETE")
    void unregisters() throws DirectoryException {
        String id = client.register(ARENA).serverId();

        client.unregister(id);

        FakeDirectoryServer.Request request = directory.requests().get(1);
        assertEquals("DELETE", request.method());
        assertEquals("/api/servers/" + id, request.path());
        assertTrue(directory.registeredIds().isEmpty());
    }

    @Test
    @Tag("F-103")
    void acceptsUnregisteringAnUnknownServer() throws DirectoryException {
        client.unregister("srv-unknown");

        assertEquals(1, directory.requests().size());
    }

    @Test
    @Tag("F-101")
    void rejectsWrongTeamKey() {
        DirectoryClient wrongKey = new DirectoryClient(directory.url(), "wrong");

        DirectoryException exception = assertThrows(DirectoryException.class,
                () -> wrongKey.register(ARENA));
        assertTrue(exception.getMessage().contains("401"));
        assertFalse(exception.getMessage().contains("wrong"), "team key must not be in messages");
    }

    @Test
    @Tag("F-102")
    void rejectsOtherErrorsOfHeartbeatAndUnregister() {
        DirectoryClient wrongKey = new DirectoryClient(directory.url(), "wrong");

        assertThrows(DirectoryException.class,
                () -> wrongKey.heartbeat("srv-1", LOBBY_TWO_PLAYERS));
        assertThrows(DirectoryException.class, () -> wrongKey.unregister("srv-1"));
    }

    @Test
    @Tag("F-105")
    @DisplayName("TF-F105 reports an unreachable directory as DirectoryException")
    void reportsUnreachableDirectory() {
        directory.stop();

        assertThrows(DirectoryException.class, () -> client.register(ARENA));
    }

    @Test
    @Tag("F-105")
    void reportsInvalidAddress() {
        DirectoryClient invalid = new DirectoryClient("not a url", FakeDirectoryServer.API_KEY);

        assertThrows(DirectoryException.class, () -> invalid.register(ARENA));
    }
}
