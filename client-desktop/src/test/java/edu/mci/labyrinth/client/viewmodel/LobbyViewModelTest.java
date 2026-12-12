package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.testdata.SampleData;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-304")
class LobbyViewModelTest {

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();

    @BeforeEach
    void login() {
        navigator.goTo(Screen.LOGIN);
        navigator.goTo(Screen.LOBBY);
        session.usernameProperty().set("Julia");
    }

    private LobbyViewModel lobbyWith(List<PlayerInfo> players) {
        return new LobbyViewModel(navigator, session, name -> players, SampleData::gameSetup);
    }

    private static PlayerInfo player(String name, PlayerColor color, boolean admin) {
        return new PlayerInfo(name, color, admin, false, true);
    }

    @Test
    void showsAllPlayersWithTheirStatus() {
        LobbyViewModel viewModel =
                new LobbyViewModel(navigator, session, SampleData::lobbyPlayers,
                        SampleData::gameSetup);

        assertEquals(SampleData.lobbyPlayers("Julia"), viewModel.players());
        assertEquals("Julia", viewModel.ownPlayerProperty().get().name());
        assertEquals(PlayerColor.RED, session.ownColorProperty().get());
        assertEquals(viewModel.players(), session.players());
    }

    @Test
    void letsTheAdminStartWithTwoPlayers() {
        LobbyViewModel viewModel = lobbyWith(List.of(
                player("Julia", PlayerColor.RED, true), player("Anna", PlayerColor.BLUE, false)));

        assertTrue(viewModel.adminProperty().get());
        assertTrue(viewModel.canStartProperty().get());
    }

    @Test
    @Tag("V-14")
    void needsTwoPlayersToStart() {
        LobbyViewModel viewModel = lobbyWith(List.of(player("Julia", PlayerColor.RED, true)));

        assertTrue(viewModel.adminProperty().get());
        assertFalse(viewModel.canStartProperty().get());

        viewModel.startGame();
        assertEquals(Screen.LOBBY, navigator.currentScreen());
    }

    @Test
    @Tag("V-13")
    void hidesTheStartFromOtherPlayers() {
        LobbyViewModel viewModel = lobbyWith(List.of(
                player("Anna", PlayerColor.RED, true), player("Julia", PlayerColor.BLUE, false)));

        assertFalse(viewModel.adminProperty().get());
        assertFalse(viewModel.canStartProperty().get());
        assertEquals(PlayerColor.BLUE, session.ownColorProperty().get());

        viewModel.startGame();
        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertNull(session.gameSetupProperty().get());
    }

    @Test
    void handlesAnOwnNameMissingFromTheLobby() {
        LobbyViewModel viewModel = lobbyWith(List.of(player("Anna", PlayerColor.RED, true)));

        assertNull(viewModel.ownPlayerProperty().get());
        assertFalse(viewModel.adminProperty().get());
        assertNull(session.ownColorProperty().get());
    }

    @Test
    void offersTheDefaultConfiguration() {
        LobbyViewModel viewModel = lobbyWith(List.of(player("Julia", PlayerColor.RED, true)));

        assertEquals(7, viewModel.rowsProperty().get());
        assertEquals(7, viewModel.colsProperty().get());
        assertEquals(4, viewModel.maxPlayersProperty().get());
        assertEquals(6, viewModel.treasuresPerPlayerProperty().get());
        assertEquals(30, viewModel.gameDurationMinutesProperty().get());
        assertEquals(3, viewModel.bonusSpawnIntervalProperty().get());
    }

    @Test
    void startsTheGameWithTheChosenConfiguration() {
        LobbyViewModel viewModel = lobbyWith(List.of(
                player("Julia", PlayerColor.RED, true), player("Anna", PlayerColor.BLUE, false)));
        viewModel.rowsProperty().set(15);
        viewModel.colsProperty().set(11);
        viewModel.treasuresPerPlayerProperty().set(4);
        viewModel.gameDurationMinutesProperty().set(10);

        viewModel.startGame();

        GameSetup setup = session.gameSetupProperty().get();
        assertEquals(15, setup.board().rows());
        assertEquals(11, setup.board().cols());
        assertEquals(List.of(PlayerColor.RED, PlayerColor.BLUE), setup.players());
        assertEquals(4, setup.treasureDecks().get(PlayerColor.RED).size());
        assertEquals(600, session.gameDurationSecondsProperty().get());
        assertEquals(Screen.GAME, navigator.currentScreen());
        assertEquals("", viewModel.errorMessageProperty().get());
    }

    @Test
    @Tag("V-15")
    void reportsAnInvalidConfiguration() {
        LobbyViewModel viewModel = lobbyWith(List.of(
                player("Julia", PlayerColor.RED, true), player("Anna", PlayerColor.BLUE, false)));
        viewModel.rowsProperty().set(3);
        viewModel.colsProperty().set(3);
        viewModel.treasuresPerPlayerProperty().set(6);

        viewModel.startGame();

        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertNull(session.gameSetupProperty().get());
        assertFalse(viewModel.errorMessageProperty().get().isEmpty());
    }

    @Test
    void leavesToTheServerSelection() {
        LobbyViewModel viewModel = lobbyWith(List.of(player("Julia", PlayerColor.RED, true)));

        viewModel.leave();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertFalse(navigator.canGoBackProperty().get());
        assertTrue(session.players().isEmpty());
        assertNull(session.ownColorProperty().get());
    }
}
