package edu.mci.labyrinth.protocol.directory;

/**
 * Answer to {@code POST /api/servers} with status {@code 201} (F-101).
 *
 * @param serverId                 identifier for heartbeat and unregistering; opaque, never
 *                                 built by the game server itself
 * @param heartbeatIntervalSeconds seconds between two heartbeats, always 10 in the standard
 */
public record RegisterServerResponse(String serverId, int heartbeatIntervalSeconds) {
}
