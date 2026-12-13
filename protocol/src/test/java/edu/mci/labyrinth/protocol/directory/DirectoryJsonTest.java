package edu.mci.labyrinth.protocol.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DirectoryJsonTest {

    @Test
    @Tag("F-101")
    @DisplayName("TF-F101 writes the register request with the field names of the OpenAPI")
    void writesRegisterRequest() throws IOException {
        String json = DirectoryJson.toJson(new RegisterServerRequest("Arena", "10.0.0.5", 9000, 4));

        assertEquals("{\"name\":\"Arena\",\"host\":\"10.0.0.5\",\"port\":9000,\"maxPlayers\":4}",
                json);
    }

    @Test
    @Tag("F-101")
    void readsRegisterResponse() throws IOException {
        RegisterServerResponse response = DirectoryJson.fromJson(
                "{\"serverId\":\"srv-1\",\"heartbeatIntervalSeconds\":10}",
                RegisterServerResponse.class);

        assertEquals(new RegisterServerResponse("srv-1", 10), response);
    }

    @Test
    @Tag("F-102")
    void writesHeartbeatWithStatusAsText() throws IOException {
        String json = DirectoryJson.toJson(
                new HeartbeatServerRequest(ServerStatus.LOBBY, 2, 4));

        assertEquals("{\"status\":\"LOBBY\",\"currentPlayers\":2,\"maxPlayers\":4}", json);
    }

    @Test
    @Tag("F-104")
    @DisplayName("TF-F104 reads the server list and ignores unknown fields")
    void readsServerList() throws IOException {
        String json = "[{\"serverId\":\"srv-1\",\"name\":\"Arena\",\"host\":\"10.0.0.5\","
                + "\"port\":9000,\"currentPlayers\":2,\"maxPlayers\":4,\"status\":\"RUNNING\","
                + "\"extra\":true}]";

        List<GetServerResponse> servers = DirectoryJson.serverListFromJson(json);

        assertEquals(List.of(new GetServerResponse("srv-1", "Arena", "10.0.0.5", 9000, 2, 4,
                ServerStatus.RUNNING)), servers);
    }

    @Test
    @Tag("F-104")
    void readsEmptyServerList() throws IOException {
        assertTrue(DirectoryJson.serverListFromJson("[]").isEmpty());
    }

    @Test
    @Tag("F-104")
    void rejectsInvalidJson() {
        assertThrows(IOException.class, () -> DirectoryJson.serverListFromJson("not json"));
    }
}
