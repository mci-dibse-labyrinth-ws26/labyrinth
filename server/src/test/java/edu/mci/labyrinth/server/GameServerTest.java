package edu.mci.labyrinth.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.LoginRejectedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class GameServerTest {

    private static final ServerSettings TWO_SEATS = new ServerSettings("Test", 9000,
            "http://localhost:8080", "", 7, 7, 2, 6, 1800, 3, 3, false, 60);

    private GameServer server;

    @BeforeEach
    void startServer() {
        server = GameServer.start(TWO_SEATS, 0, ServerVersion.current());
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    @Tag("F-201")
    void usesSettings() {
        assertEquals(TWO_SEATS, server.settings());
        assertEquals(2, server.lobby().maxPlayers());
        assertTrue(server.port() > 0);
    }

    @Test
    @Tag("F-206")
    void gameMasterStartsGameWithTwoPlayers() throws LoginRejectedException {
        server.lobby().join("Anna");
        assertFalse(server.canStart());

        server.lobby().join("Ben");
        assertTrue(server.canStart());

        assertTrue(server.startGame());

        assertTrue(server.lobby().isGameRunning());
        assertFalse(server.canStart());
    }

    @Test
    @Tag("F-206")
    void rejectsStartWithOnePlayer() throws LoginRejectedException {
        server.lobby().join("Anna");

        assertFalse(server.startGame());
        assertFalse(server.lobby().isGameRunning());
    }

    @Test
    @Tag("F-206")
    void rejectsSecondStart() throws LoginRejectedException {
        server.lobby().join("Anna");
        server.lobby().join("Ben");

        assertTrue(server.startGame());
        assertFalse(server.startGame());
    }

    @Test
    @Tag("F-201")
    @Tag("A-36")
    void passesGameValuesFromServerWindow() {
        ServerSettings settings = new ServerSettings("Test", 9000, "http://localhost:8080","",
                9, 11, 3, 5, 600, 4, 2, false, 30);

        GameStartSettings gameSettings = GameServer.toGameStartSettings(settings);

        assertEquals(new GameStartSettings(9, 11, 3, 5, 600, 4), gameSettings);
    }

    @Test
    @Tag("F-206")
    void startConditionNeedsTwoPlayersAndNoGame() {
        assertFalse(GameServer.canStart(1, false));
        assertTrue(GameServer.canStart(2, false));
        assertFalse(GameServer.canStart(4, true));
    }
}
