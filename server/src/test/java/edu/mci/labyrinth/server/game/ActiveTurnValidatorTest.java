package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("V-03")
class ActiveTurnValidatorTest {

    @Test
    void acceptsValidRequest() {
        assertDoesNotThrow(() ->
            ActiveTurnValidator.validate("red", "red"));
    }

    @Test
    void rejectsInvalidRequest() {
        var exception = assertThrows(GameCommandRejectedException.class, () ->
            ActiveTurnValidator.validate("blue", "red"));
        assertEquals(ErrorCode.NOT_YOUR_TURN, exception.errorCode());
    }
}
