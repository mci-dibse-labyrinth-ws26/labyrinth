package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;

/** Checks that the sender has the current turn (V-03). */
public final class ActiveTurnValidator {

    private ActiveTurnValidator() {
    }

    /**
     * Validates the request before any state is changed.
     *
     * @param playerId sender identifier
     * @param activePlayerId current player identifier
     * @throws GameCommandRejectedException if the validation fails
     */
    public static void validate(String playerId, String activePlayerId) throws GameCommandRejectedException {
        if (!java.util.Objects.equals(playerId, activePlayerId)) {
            throw new GameCommandRejectedException(ErrorCode.NOT_YOUR_TURN,
                "It is not your turn");
        }
    }
}
