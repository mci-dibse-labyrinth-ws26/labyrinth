package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.TurnState;

/** Checks that the requested action is permitted in the current phase (V-04). */
public final class TurnPhaseValidator {

    private TurnPhaseValidator() {
    }

    /**
     * Validates the request before any state is changed.
     *
     * @param actual current turn phase
     * @param required phase required by the command
     * @throws GameCommandRejectedException if the validation fails
     */
    public static void validate(TurnState actual, TurnState required) throws GameCommandRejectedException {
        if (actual != required) {
            throw new GameCommandRejectedException(ErrorCode.INVALID_TURN_PHASE,
                "Command is not allowed in this turn phase");
        }
    }
}
