package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.TurnState;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("V-04")
class TurnPhaseValidatorTest {

    @Test
    void acceptsValidRequest() {
        assertDoesNotThrow(() ->
            TurnPhaseValidator.validate(TurnState.WAITING_FOR_PUSH, TurnState.WAITING_FOR_PUSH));
    }

    @Test
    void rejectsInvalidRequest() {
        var exception = assertThrows(GameCommandRejectedException.class, () ->
            TurnPhaseValidator.validate(TurnState.WAITING_FOR_MOVE, TurnState.WAITING_FOR_PUSH));
        assertEquals(ErrorCode.INVALID_TURN_PHASE, exception.errorCode());
    }
}
