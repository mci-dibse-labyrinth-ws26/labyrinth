package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.server.lobby.GameStartRejectedException.Reason;

/**
 * Validates administrator permissions for starting a game (V-13).
 */
public final class StartGameAdminValidator {

    private StartGameAdminValidator() {
    }

    /**
     * Checks whether the requesting player is the lobby admin.
     *
     * @param lobby the current lobby
     * @param playerId identifier of the requesting player
     * @throws GameStartRejectedException if the player is not the admin
     */
    public static void validate(Lobby lobby, String playerId)
        throws GameStartRejectedException {

        if (!lobby.isAdmin(playerId)) {
            throw new GameStartRejectedException(
                Reason.NOT_ADMIN,
                "Only the admin may start the game");
        }
    }
}
