package edu.mci.labyrinth.protocol.directory;

/**
 * Body of {@code PUT /api/servers/{id}/heartbeat}: sign of life with the current state (F-102).
 *
 * @param status         current state of the game server
 * @param currentPlayers players currently connected, 0 to 4
 * @param maxPlayers     largest number of players, 2 to 4; sent with every heartbeat
 */
public record HeartbeatServerRequest(ServerStatus status, int currentPlayers, int maxPlayers) {
}
