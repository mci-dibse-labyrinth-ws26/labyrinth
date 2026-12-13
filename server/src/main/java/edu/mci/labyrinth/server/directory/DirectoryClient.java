package edu.mci.labyrinth.server.directory;

import edu.mci.labyrinth.protocol.directory.DirectoryJson;
import edu.mci.labyrinth.protocol.directory.HeartbeatServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;

/**
 * Sends the three requests of the game server to the shared directory server: register,
 * heartbeat and unregister (F-101 to F-103, OpenAPI of the lab protocol).
 *
 * <p>Each method sends one HTTP request and waits for the answer. The team key goes into the
 * {@code X-API-Key} header and nowhere else, in particular not into log messages or exception
 * texts.
 */
public final class DirectoryClient {

    /** Path of the server list; register, heartbeat and unregister build on it. */
    static final String SERVERS_PATH = "/api/servers";

    /** Header that carries the team key. */
    static final String API_KEY_HEADER = "X-API-Key";

    /** How long to wait for a connection or an answer, so an unreachable directory never blocks long. */
    static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient http;
    private final String baseUrl;
    private final String apiKey;

    /**
     * Creates a client for the given directory.
     *
     * @param directoryUrl address of the directory, for example {@code http://localhost:8080}
     * @param apiKey       team key of our group
     */
    public DirectoryClient(String directoryUrl, String apiKey) {
        Objects.requireNonNull(directoryUrl, "Directory URL must not be null");
        Objects.requireNonNull(apiKey, "API key must not be null");

        // Remove a trailing slash, so "http://host:8080/" and "http://host:8080" both work.
        String url = directoryUrl.strip();
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        this.baseUrl = url;
        this.apiKey = apiKey;
        this.http = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
    }

    /**
     * Registers the game server: {@code POST /api/servers} (F-101).
     *
     * @param request name, host, port and seats of the game server
     * @return the server id and heartbeat interval assigned by the directory
     * @throws DirectoryException if the directory is not reachable or does not answer 201
     */
    public RegisterServerResponse register(RegisterServerRequest request)
            throws DirectoryException {
        HttpRequest httpRequest = requestTo(SERVERS_PATH)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(toJson(request)))
                .build();

        HttpResponse<String> response = send(httpRequest);
        if (response.statusCode() != 201) {
            throw unexpected("Registration", response);
        }
        try {
            return DirectoryJson.fromJson(response.body(), RegisterServerResponse.class);
        } catch (IOException exception) {
            throw new DirectoryException("Directory sent an unreadable registration answer",
                    exception);
        }
    }

    /**
     * Sends a heartbeat: {@code PUT /api/servers/{id}/heartbeat} (F-102).
     *
     * @param serverId the id from {@link #register(RegisterServerRequest)}
     * @param request  current state and player numbers
     * @return {@code true} if the directory confirmed it; {@code false} if it answered
     *         {@code 404}, so it no longer knows the server and the caller must register again
     * @throws DirectoryException if the directory is not reachable or answers anything else
     */
    public boolean heartbeat(String serverId, HeartbeatServerRequest request)
            throws DirectoryException {
        HttpRequest httpRequest = requestTo(SERVERS_PATH + "/" + serverId + "/heartbeat")
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(toJson(request)))
                .build();

        HttpResponse<String> response = send(httpRequest);
        if (response.statusCode() == 200) {
            return true;
        }
        if (response.statusCode() == 404) {
            return false;
        }
        throw unexpected("Heartbeat", response);
    }

    /**
     * Unregisters the game server: {@code DELETE /api/servers/{id}} (F-103).
     *
     * <p>A {@code 404} counts as success, because then the server is already gone, for example
     * after a timeout in the directory.
     *
     * @param serverId the id from {@link #register(RegisterServerRequest)}
     * @throws DirectoryException if the directory is not reachable or answers anything else
     */
    public void unregister(String serverId) throws DirectoryException {
        HttpRequest httpRequest = requestTo(SERVERS_PATH + "/" + serverId)
                .DELETE()
                .build();

        HttpResponse<String> response = send(httpRequest);
        if (response.statusCode() != 204 && response.statusCode() != 404) {
            throw unexpected("Unregistering", response);
        }
    }

    /**
     * Starts a request to the given path with the team key and the timeout.
     */
    private HttpRequest.Builder requestTo(String path) throws DirectoryException {
        try {
            return HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(TIMEOUT)
                    .header(API_KEY_HEADER, apiKey);
        } catch (IllegalArgumentException exception) {
            throw new DirectoryException("Invalid directory address " + baseUrl, exception);
        }
    }

    /**
     * Sends the request and turns network errors into a {@link DirectoryException}.
     */
    private HttpResponse<String> send(HttpRequest request) throws DirectoryException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException exception) {
            throw new DirectoryException("Directory " + baseUrl + " is not reachable", exception);
        } catch (InterruptedException exception) {
            // Keep the interrupt flag, so the calling thread can still see it and end.
            Thread.currentThread().interrupt();
            throw new DirectoryException("Request to the directory was interrupted", exception);
        }
    }

    /**
     * Converts a request body to JSON.
     */
    private static String toJson(Object body) throws DirectoryException {
        try {
            return DirectoryJson.toJson(body);
        } catch (IOException exception) {
            throw new DirectoryException("Request could not be converted to JSON", exception);
        }
    }

    /**
     * Builds the exception for an unexpected status, for example {@code 401} for a wrong key.
     */
    private static DirectoryException unexpected(String action, HttpResponse<String> response) {
        return new DirectoryException(action + " failed with HTTP " + response.statusCode()
                + ": " + response.body());
    }
}
