package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.mci.labyrinth.server.lobby.GameStartRejectedException.Reason;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("V-13")
class StartGameAdminValidatorTest {

    private final Lobby lobby = new Lobby(4);

    @Test
    void acceptsAdmin() throws LoginRejectedException {
        LobbyMember anna = lobby.join("Anna");
        lobby.join("Ben");

        assertDoesNotThrow(() ->
            StartGameAdminValidator.validate(lobby, anna.playerId()));
    }

    @Test
    void rejectsNonAdmin() throws LoginRejectedException {
        lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");

        GameStartRejectedException exception = assertThrows(
            GameStartRejectedException.class,
            () -> StartGameAdminValidator.validate(lobby, ben.playerId()));

        assertEquals(Reason.NOT_ADMIN, exception.reason());
    }

    @Test
    void rejectsUnknownPlayer() throws LoginRejectedException {
        lobby.join("Anna");

        GameStartRejectedException exception = assertThrows(
            GameStartRejectedException.class,
            () -> StartGameAdminValidator.validate(lobby, "unknown"));

        assertEquals(Reason.NOT_ADMIN, exception.reason());
    }

    @Test
    void acceptsNewAdminAfterHandover() throws LoginRejectedException {
        LobbyMember anna = lobby.join("Anna");
        LobbyMember ben = lobby.join("Ben");

        lobby.leave(anna.playerId());

        assertDoesNotThrow(() ->
            StartGameAdminValidator.validate(lobby, ben.playerId()));
    }
}
