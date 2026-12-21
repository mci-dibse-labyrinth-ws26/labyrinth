package edu.mci.labyrinth.client.directory;

import edu.mci.labyrinth.client.model.ServerEntry;
import java.util.List;
import java.util.Objects;

/**
 * Answer of the directory to {@code GET /api/servers} as the connection screen needs it
 * (F-301).
 *
 * @param servers the usable servers; empty if the directory has none or cannot be reached
 * @param reachable whether the directory answered with a valid list
 */
public record ServerListResult(List<ServerEntry> servers, boolean reachable) {

    /**
     * Validates the result and copies the list.
     *
     * @throws NullPointerException if the list is {@code null}
     */
    public ServerListResult {
        servers = List.copyOf(Objects.requireNonNull(servers, "Servers"));
    }

    /**
     * Creates the result of a directory that answered.
     *
     * @param servers the usable servers, may be empty
     * @return a reachable result
     */
    public static ServerListResult of(List<ServerEntry> servers) {
        return new ServerListResult(servers, true);
    }

    /**
     * Creates the result of a directory that could not be reached or sent no valid list.
     *
     * @return an unreachable result without servers
     */
    public static ServerListResult unreachable() {
        return new ServerListResult(List.of(), false);
    }
}
