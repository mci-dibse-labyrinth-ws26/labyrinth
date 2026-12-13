package edu.mci.labyrinth.protocol.directory;

/**
 * Body of {@code POST /api/servers}: a game server registers itself (F-101).
 *
 * @param name       name shown in the server list, not blank
 * @param host       IP address or host name under which clients reach the game server
 * @param port       port of the WebSocket endpoint
 * @param maxPlayers largest number of players, 2 to 4
 */
public record RegisterServerRequest(String name, String host, int port, int maxPlayers) {
}
