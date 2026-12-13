package edu.mci.labyrinth.protocol.directory;

/**
 * One entry of the list returned by {@code GET /api/servers} (F-104).
 *
 * <p>Clients connect to {@code ws://host:port/game}.
 *
 * @param serverId       identifier assigned by the directory
 * @param name           name of the game server
 * @param host           IP address or host name of the game server
 * @param port           port of the game server
 * @param currentPlayers players currently connected
 * @param maxPlayers     largest number of players
 * @param status         current state of the game server
 */
public record GetServerResponse(
        String serverId,
        String name,
        String host,
        int port,
        int currentPlayers,
        int maxPlayers,
        ServerStatus status) {
}
