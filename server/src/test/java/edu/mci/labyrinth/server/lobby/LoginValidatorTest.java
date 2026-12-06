package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.mci.labyrinth.server.lobby.LoginRejectedException.Reason;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("V-16")
class LoginValidatorTest {

    private static final List<String> TWO_PLAYERS = List.of("Anna", "Ben");

    @Test
    void acceptsFreeNameInLobbyWithFreeSeat() {
        assertDoesNotThrow(() -> LoginValidator.validateLogin("Carla", TWO_PLAYERS, 4, false));
    }

    @Test
    void rejectsLoginWhileGameIsRunning() {
        assertReason(Reason.GAME_ALREADY_STARTED,
                () -> LoginValidator.validateLogin("Carla", TWO_PLAYERS, 4, true));
    }

    @Test
    void rejectsLoginWhenLobbyIsFull() {
        assertReason(Reason.LOBBY_FULL,
                () -> LoginValidator.validateLogin("Carla", TWO_PLAYERS, 2, false));
    }

    @Test
    @Tag("A-26")
    void rejectsTakenNameIgnoringCase() {
        assertReason(Reason.USERNAME_TAKEN,
                () -> LoginValidator.validateLogin("ANNA", TWO_PLAYERS, 4, false));
    }

    @Test
    void checksRunningGameBeforeUsername() {
        assertReason(Reason.GAME_ALREADY_STARTED,
                () -> LoginValidator.validateLogin(" ", TWO_PLAYERS, 4, true));
    }

    @Test
    void checksUsernameBeforeFreeSeat() {
        assertReason(Reason.INVALID_USERNAME,
                () -> LoginValidator.validateLogin("", TWO_PLAYERS, 2, false));
    }

    @Test
    @Tag("A-26")
    void acceptsNameOfFiftyCharactersCountingCodePoints() {
        assertDoesNotThrow(() -> LoginValidator.validateUsername("a".repeat(50)));
        assertDoesNotThrow(() -> LoginValidator.validateUsername("😀".repeat(50)));
        assertDoesNotThrow(() -> LoginValidator.validateUsername("Anna Lena"));
    }

    @Test
    @Tag("A-26")
    void rejectsMissingOrEmptyName() {
        assertReason(Reason.INVALID_USERNAME, () -> LoginValidator.validateUsername(null));
        assertReason(Reason.INVALID_USERNAME, () -> LoginValidator.validateUsername(""));
    }

    @Test
    @Tag("A-26")
    void rejectsNameLongerThanFiftyCharacters() {
        assertReason(Reason.INVALID_USERNAME,
                () -> LoginValidator.validateUsername("a".repeat(51)));
    }

    @ParameterizedTest(name = "control character, case {index}")
    @ValueSource(strings = {"Ann\u0007a", "An\tna", "Anna\n", "\u0000Anna"})
    @Tag("A-26")
    void rejectsControlCharacters(String username) {
        assertReason(Reason.INVALID_USERNAME, () -> LoginValidator.validateUsername(username));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {" Anna", "Anna ", " Anna", "Anna ", " Anna"})
    @Tag("A-26")
    void rejectsWhitespaceAtStartOrEnd(String username) {
        assertReason(Reason.INVALID_USERNAME, () -> LoginValidator.validateUsername(username));
    }

    @Test
    void rejectsMissingTakenNames() {
        assertThrows(NullPointerException.class,
                () -> LoginValidator.validateLogin("Anna", null, 4, false));
    }

    private static void assertReason(Reason expected, Executable login) {
        LoginRejectedException exception = assertThrows(LoginRejectedException.class, login);
        assertEquals(expected, exception.reason());
    }
}
