package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-303")
class LoginViewModelTest {

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();
    private LoginViewModel viewModel;

    @BeforeEach
    void openLogin() {
        session.serverProperty().set(new ServerEntry("Gruppe 6", "localhost", 9000, "Lobby", 1, 4));
        navigator.goTo(Screen.LOGIN);
        viewModel = new LoginViewModel(navigator, session);
    }

    @Test
    void describesTheChosenServer() {
        assertEquals("Gruppe 6 (localhost:9000)", viewModel.serverDescriptionProperty().get());
    }

    @Test
    void describesAMissingServer() {
        LoginViewModel withoutServer = new LoginViewModel(navigator, new ClientSession());

        assertEquals("Kein Server gewählt", withoutServer.serverDescriptionProperty().get());
    }

    @Test
    void rejectsAnEmptyName() {
        viewModel.usernameProperty().set("   ");

        assertFalse(viewModel.usernameValidProperty().get());
        assertEquals("Bitte einen Benutzernamen eingeben.", viewModel.hintProperty().get());
    }

    @Test
    void acceptsNamesFromOneToFiftyCharacters() {
        viewModel.usernameProperty().set("J");
        assertTrue(viewModel.usernameValidProperty().get());

        viewModel.usernameProperty().set("a".repeat(50));
        assertTrue(viewModel.usernameValidProperty().get());
        assertEquals("", viewModel.hintProperty().get());
    }

    @Test
    void rejectsNamesLongerThanFiftyCharacters() {
        viewModel.usernameProperty().set("a".repeat(51));

        assertFalse(viewModel.usernameValidProperty().get());
        assertEquals("Höchstens 50 Zeichen, derzeit 51.", viewModel.hintProperty().get());
    }

    @Test
    void countsCharactersNotCodeUnits() {
        assertTrue(LoginViewModel.isValidUsername("🧭".repeat(50)));
        assertFalse(LoginViewModel.isValidUsername(null));
    }

    @Test
    void storesTheStrippedNameAndOpensTheLobby() {
        viewModel.usernameProperty().set("  Julia  ");

        viewModel.login();

        assertEquals("Julia", session.usernameProperty().get());
        assertEquals(Screen.LOBBY, navigator.currentScreen());
    }

    @Test
    void staysOnTheLoginWithAnInvalidName() {
        viewModel.usernameProperty().set("");

        viewModel.login();

        assertEquals(Screen.LOGIN, navigator.currentScreen());
        assertEquals("", session.usernameProperty().get());
    }

    @Test
    void goesBackToTheServerSelection() {
        viewModel.back();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }
}
