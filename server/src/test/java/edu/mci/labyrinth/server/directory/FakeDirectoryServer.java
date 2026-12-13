package edu.mci.labyrinth.server.directory;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stand-in for the shared directory server in tests (F-105, Testplan 4.3).
 *
 * <p>Imitates the REST interface of the OpenAPI with the JDK's built-in HTTP server: register
 * ({@code 201}), heartbeat ({@code 200} or {@code 404}) and unregister ({@code 204} or
 * {@code 404}). Requests with a wrong team key get {@code 401}. Every request is recorded, so
 * tests can check what the game server sent. The tests therefore need neither the real
 * directory nor the real team key.
 */
public final class FakeDirectoryServer implements HttpHandler {

    /** Team key the fake accepts. */
    public static final String API_KEY = "test-key-0123456789-0123456789-0123";

    /** One recorded request. */
    public record Request(String method, String path, String apiKey, String body) {
    }

    private final HttpServer server;
    private final List<Request> requests = new ArrayList<>();
    private final Set<String> registeredIds = new HashSet<>();
    private int nextId = 1;

    private FakeDirectoryServer(HttpServer server) {
        this.server = server;
    }

    /**
     * Starts the fake on a free port of localhost.
     */
    public static FakeDirectoryServer start() throws IOException {
        // Port 0: the operating system picks a free port.
        return start(0);
    }

    /**
     * Starts the fake on the given port, for example to bring a stopped directory back.
     */
    public static FakeDirectoryServer start(int port) throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        FakeDirectoryServer fake = new FakeDirectoryServer(httpServer);
        httpServer.createContext("/api/servers", fake);
        httpServer.start();
        return fake;
    }

    /** Address to pass to the game server, for example {@code http://localhost:54321}. */
    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    /** Port the fake listens on. */
    public int port() {
        return server.getAddress().getPort();
    }

    /** Stops the fake, so it behaves like an unreachable directory. */
    public void stop() {
        server.stop(0);
    }

    /** Forgets all servers, like a restart of the directory; the next heartbeat gets 404. */
    public synchronized void forgetAllServers() {
        registeredIds.clear();
    }

    /** All requests received so far, oldest first. */
    public synchronized List<Request> requests() {
        return new ArrayList<>(requests);
    }

    /** Ids of the servers currently registered. */
    public synchronized Set<String> registeredIds() {
        return new HashSet<>(registeredIds);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String apiKey = exchange.getRequestHeaders().getFirst("X-API-Key");
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        int status;
        String answer;
        synchronized (this) {
            requests.add(new Request(method, path, apiKey, body));

            if (!API_KEY.equals(apiKey)) {
                status = 401;
                answer = "{\"error\":\"INVALID_API_KEY\"}";
            } else if (method.equals("POST") && path.equals("/api/servers")) {
                String id = "srv-" + nextId;
                nextId = nextId + 1;
                registeredIds.add(id);
                status = 201;
                answer = "{\"serverId\":\"" + id + "\",\"heartbeatIntervalSeconds\":10}";
            } else if (method.equals("PUT") && path.endsWith("/heartbeat")) {
                String id = idFromPath(path.substring(0, path.length() - "/heartbeat".length()));
                if (registeredIds.contains(id)) {
                    status = 200;
                    answer = "{\"acknowledged\":true}";
                } else {
                    status = 404;
                    answer = "{\"error\":\"SERVER_NOT_FOUND\"}";
                }
            } else if (method.equals("DELETE")) {
                String id = idFromPath(path);
                if (registeredIds.remove(id)) {
                    status = 204;
                    answer = "";
                } else {
                    status = 404;
                    answer = "{\"error\":\"SERVER_NOT_FOUND\"}";
                }
            } else {
                status = 405;
                answer = "";
            }
        }
        send(exchange, status, answer);
    }

    /** Takes the last part of a path such as {@code /api/servers/srv-1}. */
    private static String idFromPath(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static void send(HttpExchange exchange, int status, String answer) throws IOException {
        byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        if (bytes.length == 0) {
            // -1 tells the HTTP server that there is no body, as needed for 204.
            exchange.sendResponseHeaders(status, -1);
        } else {
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
        exchange.close();
    }
}
