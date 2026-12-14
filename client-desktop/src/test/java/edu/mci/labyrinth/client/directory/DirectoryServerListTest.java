package edu.mci.labyrinth.client.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.directory.GetServerResponse;
import edu.mci.labyrinth.protocol.directory.ServerStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DirectoryServerListTest {

    private static final String TWO_SERVERS = "["
            + "{\"serverId\":\"srv-1\",\"name\":\"Gruppe 6\",\"host\":\"10.0.0.5\",\"port\":9000,"
            + "\"currentPlayers\":1,\"maxPlayers\":4,\"status\":\"LOBBY\"},"
            + "{\"serverId\":\"srv-2\",\"name\":\"Gruppe 2\",\"host\":\"10.0.0.12\",\"port\":9100,"
            + "\"currentPlayers\":4,\"maxPlayers\":4,\"status\":\"RUNNING\"}]";

    /** Stand-in for the directory: answers every request with a fixed status and body. */
    private static final class FixedAnswer implements HttpHandler {

        private final int status;
        private final String body;
        private String lastPath;

        FixedAnswer(int status, String body) {
            this.status = status;
            this.body = body;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            lastPath = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
    }

    private HttpServer server;

    @BeforeEach
    void createServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private String startWith(FixedAnswer answer) {
        server.createContext("/", answer);
        server.start();
        return "http://localhost:" + server.getAddress().getPort();
    }

    @Test
    @Tag("F-104")
    @DisplayName("TF-F104-2 fetches the servers with GET /api/servers")
    void fetchesServers() {
        FixedAnswer answer = new FixedAnswer(200, TWO_SERVERS);
        DirectoryServerList list = new DirectoryServerList(startWith(answer) + "/");

        List<ServerEntry> servers = list.fetchServers();

        assertEquals("GET /api/servers", answer.lastPath);
        assertEquals(List.of(
                new ServerEntry("Gruppe 6", "10.0.0.5", 9000, "LOBBY", 1, 4),
                new ServerEntry("Gruppe 2", "10.0.0.12", 9100, "RUNNING", 4, 4)), servers);
    }

    @Test
    @Tag("F-104")
    void givesEmptyListOnError() {
        DirectoryServerList list = new DirectoryServerList(startWith(new FixedAnswer(500, "")));

        assertTrue(list.fetchServers().isEmpty());
    }

    @Test
    @Tag("F-104")
    void givesEmptyListOnInvalidJson() {
        DirectoryServerList list = new DirectoryServerList(
                startWith(new FixedAnswer(200, "no json")));

        assertTrue(list.fetchServers().isEmpty());
    }

    @Test
    @Tag("F-105")
    @DisplayName("TF-F105-5 gives an empty list if the directory is not reachable")
    void givesEmptyListIfUnreachable() {
        String url = startWith(new FixedAnswer(200, TWO_SERVERS));
        server.stop(0);

        assertTrue(new DirectoryServerList(url).fetchServers().isEmpty());
    }

    @Test
    @Tag("F-105")
    void givesEmptyListForInvalidAddress() {
        assertTrue(new DirectoryServerList("not a url").fetchServers().isEmpty());
    }

    @Test
    @Tag("F-104")
    void reportsAnAnsweringDirectory() {
        DirectoryServerList list = new DirectoryServerList(
                startWith(new FixedAnswer(200, "[]")), HttpClient.newHttpClient());

        ServerListResult result = list.fetch();

        assertTrue(result.reachable());
        assertTrue(result.servers().isEmpty());
    }

    @Test
    @Tag("F-308")
    void reportsADirectoryThatCannotBeUsed() {
        assertFalse(new DirectoryServerList(startWith(new FixedAnswer(500, ""))).fetch()
                .reachable());
        assertFalse(new DirectoryServerList("not a url").fetch().reachable());
    }

    @Test
    void copiesTheServersOfAResult() {
        List<ServerEntry> servers = new ArrayList<>();
        ServerListResult result = ServerListResult.of(servers);
        servers.add(ServerEntry.direct("localhost", 9000));

        assertTrue(result.servers().isEmpty());
        assertTrue(ServerListResult.unreachable().servers().isEmpty());
    }

    @Test
    @Tag("F-104")
    void skipsUnusableEntries() {
        List<GetServerResponse> servers = List.of(
                new GetServerResponse("srv-1", "Port null", "10.0.0.5", 0, 0, 4,
                        ServerStatus.UNKNOWN),
                new GetServerResponse("srv-2", null, "10.0.0.5", 9000, 0, 4, ServerStatus.LOBBY),
                new GetServerResponse("srv-3", "Ok", "10.0.0.5", 9000, 0, 4, ServerStatus.LOBBY));

        List<ServerEntry> entries = DirectoryServerList.toEntries(servers);

        assertEquals(1, entries.size());
        assertEquals("Ok", entries.get(0).name());
    }

    @Test
    void removesTrailingSlash() {
        assertEquals("http://host:8080", new DirectoryServerList(" http://host:8080/ ").baseUrl());
    }
}
