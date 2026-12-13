package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("V-02")
class PlayerActiveValidatorTest {

    @Test
    void acceptsValidRequest() {
        assertDoesNotThrow(() ->
            PlayerActiveValidator.validate(true));
    }

    @Test
    void rejectsInvalidRequest() {
        var exception = assertThrows(GameCommandRejectedException.class, () ->
            PlayerActiveValidator.validate(false));
        assertEquals(ErrorCode.PLAYER_NOT_CONNECTED, exception.errorCode());
    }
}
