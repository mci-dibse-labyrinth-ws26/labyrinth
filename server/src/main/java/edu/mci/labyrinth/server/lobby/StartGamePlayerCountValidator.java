package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.server.lobby.GameStartRejectedException.Reason;

/**
 * Validates the minimum player count for starting a game (V-14).
 */
public final class StartGamePlayerCountValidator {

    private StartGamePlayerCountValidator() {
    }

    /**
     * Checks whether enough players are present to start a game.
     *
     * @param playerCount the current number of players
     * @throws GameStartRejectedException if too few players are present
     */
    public static void validate(int playerCount)
        throws GameStartRejectedException {

        if (playerCount < GameConfig.MIN_PLAYERS) {
            throw new GameStartRejectedException(
                Reason.NOT_ENOUGH_PLAYERS,
                "At least " + GameConfig.MIN_PLAYERS
                    + " players are required");
        }
    }
}
