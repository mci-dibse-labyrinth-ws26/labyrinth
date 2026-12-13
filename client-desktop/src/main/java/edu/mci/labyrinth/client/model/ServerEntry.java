package edu.mci.labyrinth.client.model;

import java.util.Objects;

/**
 * A game server the player can connect to, either from the server list of the directory
 * (F-301) or entered directly by host and port (F-302).
 *
 * @param name display name of the server
 * @param host host name or IP address
 * @param port TCP port of the game server
 * @param status status as reported by the directory, shown as it is
 * @param currentPlayers number of players connected to the server
 * @param maxPlayers largest number of players the server accepts
 */
public record ServerEntry(
        String name,
        String host,
        int port,
        String status,
        int currentPlayers,
        int maxPlayers) {

    /** Smallest valid TCP port. */
    public static final int MIN_PORT = 1;

    /** Largest valid TCP port. */
    public static final int MAX_PORT = 65_535;

    /** Status shown for a server that was entered directly and is not known to the directory. */
    public static final String DIRECT_STATUS = "Direktverbindung";

    /**
     * Validates the entry.
     *
     * @throws NullPointerException if a text is {@code null}
     * @throws IllegalArgumentException if the port or a player count is out of range
     */
    public ServerEntry {
        Objects.requireNonNull(name, "Name");
        Objects.requireNonNull(host, "Host");
        Objects.requireNonNull(status, "Status");
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("Port must be between " + MIN_PORT + " and "
                    + MAX_PORT + ", was " + port);
        }
        if (currentPlayers < 0 || maxPlayers < 0) {
            throw new IllegalArgumentException("Player counts must not be negative");
        }
    }

    /**
     * Creates an entry for a server entered directly by host and port (F-302).
     *
     * @param host host name or IP address
     * @param port TCP port of the game server
     * @return entry named after its address, without player counts
     */
    public static ServerEntry direct(String host, int port) {
        return new ServerEntry(host + ":" + port, host, port, DIRECT_STATUS, 0, 0);
    }

    /**
     * Returns the address in the form {@code host:port}.
     *
     * @return host and port separated by a colon
     */
    public String address() {
        return host + ":" + port;
    }
}
