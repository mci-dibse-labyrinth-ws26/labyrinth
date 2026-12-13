package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.server.ManualScheduler;
import edu.mci.labyrinth.server.TestClock;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.Lobby;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("A-20")
@Tag("F-206")
@Tag("AE-6")
class AutoStartTest {

    private final TestClock clock = new TestClock();
    private final ManualScheduler scheduler = new ManualScheduler();
    private final Lobby lobby = new Lobby(4);

    private ConnectionHandler handler = new ConnectionHandler(
        lobby, new MessageCodec(), clock, scheduler, "1.2.3");

    @AfterEach
    void shutdown() {
        handler.shutdown();
    }

    @Test
    void doesNotStartWithOnePlayer() {
        login("a", "Anna");

        advance(120);

        assertFalse(lobby.isGameRunning());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void startsAfterCountdownWithTwoPlayers() {
        login("a", "Anna");
        login("b", "Ben");

        advance(59);
        assertFalse(lobby.isGameRunning());

        advance(1);
        assertTrue(lobby.isGameRunning());
        assertEquals(1, scheduler.pending(), "only the turn deadline remains");
    }

    @Test
    void startsImmediatelyWithFourPlayers() {
        login("a", "Anna");
        login("b", "Ben");
        login("c", "Carla");

        assertFalse(lobby.isGameRunning());

        login("d", "David");

        assertTrue(lobby.isGameRunning());
        assertEquals(1, scheduler.pending(), "only the turn deadline remains");
    }

    @Test
    void thirdPlayerDoesNotRestartCountdown() {
        login("a", "Anna");
        login("b", "Ben");

        advance(30);
        login("c", "Carla");

        advance(29);
        assertFalse(lobby.isGameRunning());

        advance(1);
        assertTrue(lobby.isGameRunning());
    }

    @Test
    @Tag("A-40")
    void cancelsCountdownWhenPlayerLeaves() {
        login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        advance(30);
        handler.onClose(ben);

        advance(60);

        assertFalse(lobby.isGameRunning());
        assertEquals(0, scheduler.pending());
    }

    @Test
    @Tag("A-40")
    void startsNewCountdownWhenEnoughPlayersRejoin() {
        login("a", "Anna");
        FakeConnection ben = login("b", "Ben");

        advance(30);
        handler.onClose(ben);

        login("c", "Carla");

        advance(30);
        assertFalse(lobby.isGameRunning());

        advance(30);
        assertTrue(lobby.isGameRunning());
    }

    @Test
    void respectsDisabledAutoStart() {
        handler = new ConnectionHandler(
            lobby, new MessageCodec(), clock, scheduler,
            "1.2.3", false, Duration.ofSeconds(60));

        login("a", "Anna");
        login("b", "Ben");
        login("c", "Carla");
        login("d", "David");

        advance(120);

        assertFalse(lobby.isGameRunning());
        assertEquals(0, scheduler.pending());
    }

    @Test
    void respectsCustomCountdown() {
        handler = new ConnectionHandler(
            lobby, new MessageCodec(), clock, scheduler,
            "1.2.3", true, Duration.ofSeconds(10));

        login("a", "Anna");
        login("b", "Ben");

        advance(9);
        assertFalse(lobby.isGameRunning());

        advance(1);
        assertTrue(lobby.isGameRunning());
    }

    @Test
    void serverStartCancelsCountdown() {
        login("a", "Anna");
        login("b", "Ben");

        assertTrue(handler.startGameFromServer());
        assertTrue(lobby.isGameRunning());
        assertEquals(1, scheduler.pending(), "only the turn deadline remains");

        advance(60);

        assertTrue(lobby.isGameRunning());
        assertFalse(handler.startGameFromServer());
    }

    @Test
    void rejectsServerStartWithInsufficientPlayers() {
        login("a", "Anna");

        assertFalse(handler.startGameFromServer());
        assertFalse(lobby.isGameRunning());
    }

    @Test
    @Tag("A-06")
    void preservesPlayerColorsWhenStartingGame() {
        login("a", "Anna");
        login("b", "Ben");

        assertTrue(handler.startGameFromServer());

        GameSetup setup = handler.gameSetup();

        assertNotNull(setup);
        assertEquals(
            List.of(PlayerColor.RED, PlayerColor.BLUE),
            setup.players());

        assertEquals(new Position(0, 0),
            setup.startPositions().get(PlayerColor.RED));

        assertEquals(new Position(6, 6),
            setup.startPositions().get(PlayerColor.BLUE));

        assertEquals(7, setup.board().rows());
        assertEquals(7, setup.board().cols());
    }

    @Test
    @Tag("A-06")
    void preservesJoinOrderAfterColorReassignment() {
        FakeConnection anna = login("a", "Anna");
        login("b", "Ben");
        login("c", "Carla");

        handler.onClose(anna);

        login("d", "David");

        assertTrue(handler.startGameFromServer());

        GameSetup setup = handler.gameSetup();

        assertNotNull(setup);
        assertEquals(
            List.of(PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.RED),
            setup.players());

        assertEquals(new Position(0, 0),
            setup.startPositions().get(PlayerColor.BLUE));

        assertEquals(new Position(6, 6),
            setup.startPositions().get(PlayerColor.GREEN));

        assertEquals(new Position(0, 6),
            setup.startPositions().get(PlayerColor.RED));
    }

    @Test
    void duplicateStartDoesNotReplaceGameSetup() {
        login("a", "Anna");
        login("b", "Ben");

        assertTrue(handler.startGameFromServer());

        GameSetup original = handler.gameSetup();

        assertNotNull(original);
        assertFalse(handler.startGameFromServer());

        assertSame(original, handler.gameSetup());
    }

    @Test
    @Tag("A-06")
    @Tag("A-35")
    @Tag("A-36")
    void newAdminStartsCustomGameWithMissingColor() {
        FakeConnection anna = login("a", "Anna");
        FakeConnection ben = login("b", "Ben");
        login("c", "Carla");

        handler.onClose(anna);

        handler.onMessage(ben, """
            {
                "type": "START_GAME",
                "data": {
                    "boardSize": {
                        "rows": 5,
                        "cols": 5
                    },
                    "maxPlayers": 2,
                    "treasureCardCount": 4,
                    "gameDurationInSeconds": 600,
                    "bonusSpawnInterval": 0
                }
            }
            """);

        assertTrue(lobby.isGameRunning());

        GameSetup setup = handler.gameSetup();

        assertNotNull(setup);

        assertEquals(
            List.of(PlayerColor.BLUE, PlayerColor.GREEN),
            setup.players());

        assertEquals(5, setup.board().rows());
        assertEquals(5, setup.board().cols());

        assertEquals(new Position(0, 0),
            setup.startPositions().get(PlayerColor.BLUE));

        assertEquals(new Position(4, 4),
            setup.startPositions().get(PlayerColor.GREEN));

        assertEquals(4,
            setup.treasureDecks().get(PlayerColor.BLUE).size());

        assertEquals(4,
            setup.treasureDecks().get(PlayerColor.GREEN).size());

        assertEquals(1, scheduler.pending(), "only the turn deadline remains");
    }

    @Test
    @Tag("A-36")
    void automaticStartUsesConfiguredGameDefaults() {
        GameStartSettings defaults =
            new GameStartSettings(5, 5, 4, 3, 600, 0);

        handler = new ConnectionHandler(
            lobby, new MessageCodec(), clock, scheduler,
            "1.2.3", true, Duration.ofSeconds(60), defaults);

        login("a", "Anna");
        login("b", "Ben");

        advance(60);

        assertTrue(lobby.isGameRunning());

        GameSetup setup = handler.gameSetup();

        assertNotNull(setup);
        assertEquals(5, setup.board().rows());
        assertEquals(5, setup.board().cols());
        assertEquals(3, setup.treasureDecks().get(PlayerColor.RED).size());
        assertEquals(defaults, handler.activeGameSettings());
    }

    private FakeConnection login(String id, String username) {
        FakeConnection connection = new FakeConnection(id);

        handler.onConnect(connection);
        handler.onMessage(connection,
            "{\"type\":\"CONNECT\",\"data\":{\"username\":\""
                + username + "\"}}");

        return connection;
    }

    private void advance(long seconds) {
        Duration duration = Duration.ofSeconds(seconds);

        clock.advance(duration);
        scheduler.advance(duration);
    }
}
