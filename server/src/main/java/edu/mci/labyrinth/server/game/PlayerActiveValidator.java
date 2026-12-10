package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;

/** Checks that the sender is an active, connected participant (V-02). */
public final class PlayerActiveValidator {

    private PlayerActiveValidator() {
    }

    /**
     * Validates the request before any state is changed.
     *
     * @param active whether the sender is connected and active
     * @throws GameCommandRejectedException if the validation fails
     */
    public static void validate(boolean active) throws GameCommandRejectedException {
        if (!active) {
            throw new GameCommandRejectedException(ErrorCode.PLAYER_NOT_CONNECTED,
                "Player is not an active participant");
        }
    }
}
