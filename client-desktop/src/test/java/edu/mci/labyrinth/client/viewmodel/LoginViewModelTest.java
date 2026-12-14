package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.client.net.FakeGameServer;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import java.net.ConnectException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-303")
class LoginViewModelTest {

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();
    private final FakeGameServer server = new FakeGameServer();
    private final GameServerClient client = server.newClient();
    private LoginViewModel viewModel;

    @BeforeEach
    void openLogin() {
        session.serverProperty().set(new ServerEntry("Gruppe 6", "localhost", 9000, "Lobby", 1, 4));
        navigator.goTo(Screen.LOGIN);
        viewModel = new LoginViewModel(navigator, session, client);
    }

    private void loginAs(String name) {
        viewModel.usernameProperty().set(name);
        viewModel.login();
    }

    @Test
    void describesTheChosenServer() {
        assertEquals("Gruppe 6 (localhost:9000)", viewModel.serverDescriptionProperty().get());
    }

    @Test
    void describesAMissingServer() {
        LoginViewModel withoutServer = new LoginViewModel(navigator, new ClientSession(), client);
        withoutServer.usernameProperty().set("Julia");

        assertEquals("Kein Server gewählt", withoutServer.serverDescriptionProperty().get());
        assertFalse(withoutServer.canLoginProperty().get());
        withoutServer.login();
        assertEquals(0, server.connects());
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
    void sendsTheStrippedNameAfterServerInfo() {
        loginAs("  Julia  ");

        assertEquals("Julia", session.usernameProperty().get());
        assertEquals(session.serverProperty().get(), server.server());

        server.sendServerInfo();

        ConnectMessage connect = assertInstanceOf(ConnectMessage.class, server.lastSent());
        assertEquals("Julia", connect.data().username());
    }

    @Test
    void opensTheLobbyOnceTheServerAcceptsTheLogin() {
        loginAs("Julia");
        server.sendServerInfo();
        assertEquals(Screen.LOGIN, navigator.currentScreen());

        server.acceptLogin("p1", "Julia", PlayerColor.RED, true);

        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertFalse(viewModel.busyProperty().get());
    }

    @Test
    void locksTheInputWhileLoggingIn() {
        loginAs("Julia");

        assertTrue(viewModel.busyProperty().get());
        assertFalse(viewModel.canLoginProperty().get());
        assertEquals(LoginViewModel.CONNECTING_HINT, viewModel.hintProperty().get());

        viewModel.login();
        assertEquals(1, server.connects());
    }

    @Test
    @Tag("F-308")
    @Tag("V-16")
    void showsARejectedNameAndAllowsAnotherTry() {
        loginAs("Julia");
        server.sendServerInfo();

        server.sendError(ErrorCode.USERNAME_TAKEN, "CONNECT");

        assertEquals(Screen.LOGIN, navigator.currentScreen());
        assertEquals(ErrorTexts.forCode(ErrorCode.USERNAME_TAKEN),
                viewModel.errorMessageProperty().get());
        assertFalse(viewModel.busyProperty().get());
        assertTrue(viewModel.canLoginProperty().get());

        loginAs("Julia2");
        assertEquals(2, server.connects());
        assertEquals("", viewModel.errorMessageProperty().get());
    }

    @Test
    @Tag("F-308")
    void showsAServerThatCannotBeReached() {
        server.failNextConnect(new ConnectException("refused"));

        loginAs("Julia");

        assertEquals("Der Server ist nicht erreichbar. Bitte Host und Port prüfen.",
                viewModel.errorMessageProperty().get());
        assertEquals(Screen.LOGIN, navigator.currentScreen());
    }

    @Test
    void startsWithoutTheErrorOfAnEarlierScreen() {
        server.failNextConnect(new ConnectException("refused"));
        client.connect(session.serverProperty().get(), "Julia");

        LoginViewModel again = new LoginViewModel(navigator, session, client);

        assertEquals("", again.errorMessageProperty().get());
    }

    @Test
    void staysOnTheLoginWithAnInvalidName() {
        viewModel.usernameProperty().set("");

        viewModel.login();

        assertEquals(Screen.LOGIN, navigator.currentScreen());
        assertEquals("", session.usernameProperty().get());
        assertEquals(0, server.connects());
    }

    @Test
    void goesBackToTheServerSelection() {
        viewModel.back();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }

    @Test
    void cancelsALoginInProgressWhenGoingBack() {
        loginAs("Julia");

        viewModel.back();

        assertTrue(server.isClosed());
        assertEquals(GameServerClient.State.DISCONNECTED, client.stateProperty().get());
        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }

    @Test
    void stopsReactingAfterDispose() {
        viewModel.dispose();
        navigator.goBack();

        server.logIn(client, session.serverProperty().get(),
                FakeGameServer.player("p1", "Julia", PlayerColor.RED, true));

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
    }
}
