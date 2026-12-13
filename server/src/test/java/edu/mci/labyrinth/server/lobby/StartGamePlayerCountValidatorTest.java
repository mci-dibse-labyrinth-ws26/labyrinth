package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.mci.labyrinth.server.lobby.GameStartRejectedException.Reason;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("V-14")
class StartGamePlayerCountValidatorTest {

    @Test
    void rejectsZeroPlayers() {
        assertRejected(0);
    }

    @Test
    void rejectsOnePlayer() {
        assertRejected(1);
    }

    @Test
    void acceptsTwoPlayers() {
        assertDoesNotThrow(() ->
            StartGamePlayerCountValidator.validate(2));
    }

    @Test
    void acceptsThreePlayers() {
        assertDoesNotThrow(() ->
            StartGamePlayerCountValidator.validate(3));
    }

    @Test
    void acceptsFourPlayers() {
        assertDoesNotThrow(() ->
            StartGamePlayerCountValidator.validate(4));
    }

    private void assertRejected(int playerCount) {
        GameStartRejectedException exception = assertThrows(
            GameStartRejectedException.class,
            () -> StartGamePlayerCountValidator.validate(playerCount));

        assertEquals(Reason.NOT_ENOUGH_PLAYERS, exception.reason());
    }
}
