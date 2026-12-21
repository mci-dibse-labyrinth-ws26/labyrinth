package edu.mci.labyrinth.client.directory;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.directory.DirectoryJson;
import edu.mci.labyrinth.protocol.directory.GetServerResponse;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reads the list of game servers from the shared directory: {@code GET /api/servers} (F-104).
 *
 * <p>No team key is needed for this request. If the directory is not reachable, the list is
 * empty, so the player can still connect directly by host and port (F-302).
 */
public final class DirectoryServerList {

    /** Address used if none is given on the command line (A-45). */
    public static final String DEFAULT_URL = "http://localhost:8080";

    /** Path of the server list. */
    static final String SERVERS_PATH = "/api/servers";

    /** How long to wait for the directory before showing an empty list. */
    static final Duration TIMEOUT = Duration.ofSeconds(3);

    private static final System.Logger LOG = System.getLogger(DirectoryServerList.class.getName());

    private final HttpClient http;
    private final String baseUrl;

    /**
     * Creates a server list for the given directory.
     *
     * @param directoryUrl address of the directory, for example {@code http://localhost:8080}
     */
    public DirectoryServerList(String directoryUrl) {
        this(directoryUrl, HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build());
    }

    /**
     * Creates a server list for the given directory that uses an existing HTTP client, so
     * several lists can share one client.
     *
     * @param directoryUrl address of the directory, for example {@code http://localhost:8080}
     * @param http client for the requests; should have a connect timeout
     */
    public DirectoryServerList(String directoryUrl, HttpClient http) {
        Objects.requireNonNull(directoryUrl, "Directory URL must not be null");
        this.http = Objects.requireNonNull(http, "HTTP client must not be null");

        // Remove a trailing slash, so "http://host:8080/" and "http://host:8080" both work.
        String url = directoryUrl.strip();
        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        this.baseUrl = url;
    }

    /**
     * Returns the address of the directory.
     *
     * @return the address without a trailing slash
     */
    public String baseUrl() {
        return baseUrl;
    }

    /**
     * Fetches the current servers from the directory (F-104).
     *
     * <p>Entries the client cannot use, such as port {@code 0}, are left out.
     *
     * @return the servers; an empty list if the directory is not reachable or answers with an
     *         error
     */
    public List<ServerEntry> fetchServers() {
        return fetch().servers();
    }

    /**
     * Fetches the current servers from the directory and tells whether it answered (F-104).
     *
     * <p>Unlike {@link #fetchServers()}, the result tells an empty directory apart from one that
     * cannot be reached, so the player sees why the list is empty (F-308).
     *
     * @return the usable servers, or an unreachable result if the address is invalid, the
     *         directory does not answer, answers with an error or sends no valid list
     */
    public ServerListResult fetch() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + SERVERS_PATH))
                    .timeout(TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                LOG.log(System.Logger.Level.WARNING, "Directory {0} answered HTTP {1}", baseUrl,
                        response.statusCode());
                return ServerListResult.unreachable();
            }
            List<GetServerResponse> servers = DirectoryJson.serverListFromJson(response.body());
            return ServerListResult.of(toEntries(servers));
        } catch (IOException | IllegalArgumentException exception) {
            LOG.log(System.Logger.Level.WARNING, "Directory {0} is not reachable: {1}", baseUrl,
                    exception.getMessage());
            return ServerListResult.unreachable();
        } catch (InterruptedException exception) {
            // Keep the interrupt flag, so the calling thread can still see it.
            Thread.currentThread().interrupt();
            return ServerListResult.unreachable();
        }
    }

    /**
     * Converts the answer of the directory into entries for the connection screen.
     *
     * @param servers the servers as sent by the directory
     * @return the usable servers
     */
    static List<ServerEntry> toEntries(List<GetServerResponse> servers) {
        List<ServerEntry> entries = new ArrayList<>();
        for (GetServerResponse server : servers) {
            if (isUsable(server)) {
                entries.add(new ServerEntry(server.name(), server.host(), server.port(),
                        server.status().name(), server.currentPlayers(), server.maxPlayers()));
            } else {
                LOG.log(System.Logger.Level.INFO, "Skipping unusable directory entry {0}",
                        server.serverId());
            }
        }
        return entries;
    }

    /**
     * Checks that an entry has everything the client needs to connect.
     */
    private static boolean isUsable(GetServerResponse server) {
        return server.name() != null
                && server.host() != null
                && server.status() != null
                && server.port() >= ServerEntry.MIN_PORT
                && server.port() <= ServerEntry.MAX_PORT
                && server.currentPlayers() >= 0
                && server.maxPlayers() >= 0;
    }
}
