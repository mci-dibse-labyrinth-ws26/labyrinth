package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.net.FakeGameServer.player;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.client.net.FakeGameServer;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.client.testdata.SampleData;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.Tile;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-304")
class LobbyViewModelTest {

    private static final ServerEntry SERVER = ServerEntry.direct("localhost", 9000);
    private static final LobbyPlayer JULIA =
            player("p1", "Julia", edu.mci.labyrinth.protocol.model.PlayerColor.RED, true);
    private static final LobbyPlayer ANNA =
            player("p2", "Anna", edu.mci.labyrinth.protocol.model.PlayerColor.BLUE, false);
    private static final Tile SPARE = new Tile(List.of(Direction.UP, Direction.DOWN), 0, null,
            null, false);

    private final Navigator navigator = new Navigator(Screen.CONNECTION);
    private final ClientSession session = new ClientSession();
    private final FakeGameServer server = new FakeGameServer();
    private final GameServerClient client = server.newClient();

    @BeforeEach
    void openLobby() {
        navigator.goTo(Screen.LOGIN);
        navigator.goTo(Screen.LOBBY);
        session.usernameProperty().set("Julia");
    }

    /** Logs in as Julia, delivers the lobby and opens the lobby view. */
    private LobbyViewModel lobbyWith(boolean canStart, LobbyPlayer... players) {
        server.logIn(client, SERVER, JULIA);
        server.sendLobby(canStart, players);
        return new LobbyViewModel(navigator, session, client, SampleData::gameSetup);
    }

    private static LobbyPlayer notAdmin(LobbyPlayer player) {
        return new LobbyPlayer(player.playerId(), player.username(), player.playerColor(), false,
                player.isAiControlled(), player.isConnected());
    }

    private static LobbyPlayer asAdmin(LobbyPlayer player) {
        return new LobbyPlayer(player.playerId(), player.username(), player.playerColor(), true,
                player.isAiControlled(), player.isConnected());
    }

    @Test
    void showsAllPlayersWithTheirStatus() {
        LobbyPlayer bot = new LobbyPlayer("p3", "Bot Berta",
                edu.mci.labyrinth.protocol.model.PlayerColor.GREEN, false, true, true);
        LobbyPlayer away = new LobbyPlayer("p4", "Chris",
                edu.mci.labyrinth.protocol.model.PlayerColor.YELLOW, false, false, false);

        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA, bot, away);

        assertEquals(List.of(
                new PlayerInfo("Julia", PlayerColor.RED, true, false, true),
                new PlayerInfo("Anna", PlayerColor.BLUE, false, false, true),
                new PlayerInfo("Bot Berta", PlayerColor.GREEN, false, true, true),
                new PlayerInfo("Chris", PlayerColor.YELLOW, false, false, false)),
                viewModel.players());
        assertEquals("Julia", viewModel.ownPlayerProperty().get().name());
        assertEquals(PlayerColor.RED, session.ownColorProperty().get());
        assertEquals(viewModel.players(), session.players());
    }

    @Test
    void followsTheLobbyOfTheServer() {
        LobbyViewModel viewModel = lobbyWith(false, JULIA);

        server.sendLobby(true, JULIA, ANNA);
        server.deliver(new PlayerUpdatedMessage(new PlayerUpdatedMessage.Data("p2", true, null)));

        assertEquals(2, viewModel.players().size());
        assertTrue(viewModel.players().get(1).aiControlled());
        assertEquals(viewModel.players(), session.players());
    }

    @Test
    void letsTheAdminStartWithTwoPlayers() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);

        assertTrue(viewModel.adminProperty().get());
        assertTrue(viewModel.canStartProperty().get());
    }

    @Test
    @Tag("V-14")
    void needsTwoPlayersToStart() {
        LobbyViewModel viewModel = lobbyWith(false, JULIA);

        assertTrue(viewModel.adminProperty().get());
        assertFalse(viewModel.canStartProperty().get());

        viewModel.startGame();
        assertFalse(server.lastSent() instanceof StartGameMessage);
        assertEquals(Screen.LOBBY, navigator.currentScreen());
    }

    @Test
    @Tag("V-13")
    void hidesTheStartFromOtherPlayers() {
        LobbyViewModel viewModel = lobbyWith(true, asAdmin(ANNA), notAdmin(JULIA));

        assertFalse(viewModel.adminProperty().get());
        assertFalse(viewModel.canStartProperty().get());
        assertEquals(PlayerColor.RED, session.ownColorProperty().get());

        viewModel.startGame();
        assertFalse(server.lastSent() instanceof StartGameMessage);
    }

    @Test
    @Tag("F-207")
    void showsTheConfigurationWhenTheAdminRoleMovesToTheOwnPlayer() {
        LobbyViewModel viewModel = lobbyWith(true, asAdmin(ANNA), notAdmin(JULIA));

        server.sendLobby(true, JULIA, notAdmin(ANNA));

        assertTrue(viewModel.adminProperty().get());
        assertTrue(viewModel.canStartProperty().get());
    }

    @Test
    void handlesAnOwnPlayerMissingFromTheLobby() {
        LobbyViewModel viewModel = lobbyWith(true, ANNA);

        assertNull(viewModel.ownPlayerProperty().get());
        assertFalse(viewModel.adminProperty().get());
        assertNull(session.ownColorProperty().get());
    }

    @Test
    void offersTheDefaultConfiguration() {
        LobbyViewModel viewModel = lobbyWith(false, JULIA);

        assertEquals(7, viewModel.rowsProperty().get());
        assertEquals(7, viewModel.colsProperty().get());
        assertEquals(4, viewModel.maxPlayersProperty().get());
        assertEquals(6, viewModel.treasuresPerPlayerProperty().get());
        assertEquals(30, viewModel.gameDurationMinutesProperty().get());
        assertEquals(3, viewModel.bonusSpawnIntervalProperty().get());
    }

    @Test
    void sendsTheChosenConfigurationWithStartGame() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);
        viewModel.rowsProperty().set(15);
        viewModel.colsProperty().set(11);
        viewModel.maxPlayersProperty().set(3);
        viewModel.treasuresPerPlayerProperty().set(4);
        viewModel.gameDurationMinutesProperty().set(10);
        viewModel.bonusSpawnIntervalProperty().set(0);

        viewModel.startGame();

        StartGameMessage start = assertInstanceOf(StartGameMessage.class, server.lastSent());
        assertEquals(new StartGameMessage.Data(new StartGameMessage.BoardSize(15, 11), 3, 4, 600,
                null, 0), start.data());
        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertFalse(viewModel.canStartProperty().get());
        assertEquals("", viewModel.errorMessageProperty().get());
    }

    @Test
    void opensTheGameWhenTheServerStartsIt() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);
        viewModel.treasuresPerPlayerProperty().set(4);
        viewModel.startGame();

        server.startGame(9, 11);

        GameSetup setup = session.gameSetupProperty().get();
        assertEquals(9, setup.board().rows());
        assertEquals(11, setup.board().cols());
        assertEquals(List.of(PlayerColor.RED, PlayerColor.BLUE), setup.players());
        assertEquals(4, setup.treasureDecks().get(PlayerColor.RED).size());
        int secondsLeft = session.gameDurationSecondsProperty().get();
        assertTrue(secondsLeft > 1700 && secondsLeft <= 1800, String.valueOf(secondsLeft));
        assertEquals(Screen.GAME, navigator.currentScreen());
    }

    @Test
    void opensTheGameForPlayersWhoAreNotAdmin() {
        lobbyWith(true, asAdmin(ANNA), notAdmin(JULIA));

        server.startGame(7, 7);

        assertEquals(Screen.GAME, navigator.currentScreen());
        assertEquals(List.of(PlayerColor.BLUE, PlayerColor.RED),
                session.gameSetupProperty().get().players());
    }

    @Test
    void opensASmallGameForPlayersWhoDoNotKnowTheTreasureCount() {
        LobbyViewModel viewModel = lobbyWith(true, asAdmin(ANNA), notAdmin(JULIA));
        assertEquals(6, viewModel.treasuresPerPlayerProperty().get());

        server.startGame(3, 3);

        GameSetup setup = session.gameSetupProperty().get();
        assertEquals(Screen.GAME, navigator.currentScreen());
        assertEquals(3, setup.board().rows());
        assertEquals(3, setup.treasureDecks().get(PlayerColor.RED).size());
        assertEquals(3, setup.treasureDecks().get(PlayerColor.BLUE).size());
        assertEquals("", viewModel.errorMessageProperty().get());
    }

    @Test
    void reducesOnlyTheTreasuresThatDoNotFitTheBoard() {
        assertEquals(new GameConfig(7, 7, 4, 6), LobbyViewModel.placeholderConfig(7, 7, 4, 6));
        assertEquals(new GameConfig(3, 3, 2, 3), LobbyViewModel.placeholderConfig(3, 3, 2, 6));
        assertEquals(new GameConfig(3, 3, 4, 1), LobbyViewModel.placeholderConfig(3, 3, 4, 6));
        assertEquals(new GameConfig(5, 5, 2, 1), LobbyViewModel.placeholderConfig(5, 5, 2, 0));
        assertNull(LobbyViewModel.placeholderConfig(8, 7, 2, 6));
        assertNull(LobbyViewModel.placeholderConfig(7, 7, 1, 6));
    }

    @Test
    void staysInTheLobbyWhenTheGameCannotBeShown() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);

        server.startGame(8, 7);

        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertNull(session.gameSetupProperty().get());
        assertTrue(viewModel.errorMessageProperty().get().startsWith("Die Partie hat begonnen"));
    }

    @Test
    @Tag("V-15")
    void reportsAnInvalidConfigurationWithoutSendingIt() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);
        viewModel.rowsProperty().set(3);
        viewModel.colsProperty().set(3);
        viewModel.treasuresPerPlayerProperty().set(6);

        viewModel.startGame();

        assertFalse(server.lastSent() instanceof StartGameMessage);
        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertNull(session.gameSetupProperty().get());
        assertEquals(LobbyViewModel.INVALID_CONFIG_TEXT, viewModel.errorMessageProperty().get());
    }

    @Test
    @Tag("F-308")
    void showsAStartRejectedByTheServer() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);
        viewModel.startGame();

        server.sendError(ErrorCode.INVALID_CONFIG, "START_GAME");

        assertEquals(ErrorTexts.forCode(ErrorCode.INVALID_CONFIG),
                viewModel.errorMessageProperty().get());
        assertTrue(viewModel.canStartProperty().get());
        assertEquals(Screen.LOBBY, navigator.currentScreen());
    }

    @Test
    @Tag("F-308")
    void showsALostConnection() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);

        assertTrue(viewModel.connectedProperty().get());

        server.closeByServer();

        assertFalse(viewModel.connectedProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, viewModel.errorMessageProperty().get());
        assertTrue(viewModel.players().isEmpty());
        assertFalse(viewModel.canStartProperty().get());
        assertEquals(Screen.LOBBY, navigator.currentScreen());
    }

    @Test
    void leavesToTheServerSelection() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);

        viewModel.leave();

        assertInstanceOf(DisconnectMessage.class, server.lastSent());
        assertTrue(server.isClosed());
        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertFalse(navigator.canGoBackProperty().get());
        assertTrue(session.players().isEmpty());
        assertNull(session.ownColorProperty().get());
    }

    @Test
    void stopsReactingAfterDispose() {
        LobbyViewModel viewModel = lobbyWith(true, JULIA, ANNA);

        viewModel.dispose();
        server.startGame(7, 7);

        assertEquals(Screen.LOBBY, navigator.currentScreen());
        assertFalse(viewModel.canStartProperty().get());
    }

    @Test
    @Tag("F-223")
    void computesTheRemainingGameTime() {
        Instant now = Instant.parse("2026-12-14T10:00:00Z");

        assertEquals(1800, LobbyViewModel.secondsUntil("2026-12-14T10:30:00Z", now));
        assertEquals(23 * 3600, LobbyViewModel.secondsUntil("2026-12-15T09:00:00Z", now));
        assertEquals(0, LobbyViewModel.secondsUntil("2026-12-14T09:30:00Z", now));
        assertEquals(0, LobbyViewModel.secondsUntil("tomorrow", now));
        assertEquals(0, LobbyViewModel.secondsUntil(null, now));
    }

    @Test
    @Tag("F-223")
    void treatsTheEndOfAnUnlimitedGameAsUnlimited() {
        Instant now = Instant.parse("2026-12-14T10:00:00Z");

        // Standard 4.0.0: start plus 24 hours, arriving a few seconds late.
        assertEquals(0, LobbyViewModel.secondsUntil("2026-12-15T09:59:55Z", now));
        // Our server: a time far in the future.
        assertEquals(0, LobbyViewModel.secondsUntil("9999-12-31T23:59:59Z", now));
    }

    @Test
    void showsAnUnlimitedGameOfTheServerAsUnlimited() {
        lobbyWith(true, asAdmin(ANNA), notAdmin(JULIA));

        server.deliver(new GameStartedMessage(new GameStartedMessage.Data(7, 7,
                "9999-12-31T23:59:59Z", SPARE)));

        assertEquals(0, session.gameDurationSecondsProperty().get());
        assertEquals(Screen.GAME, navigator.currentScreen());
    }
}
