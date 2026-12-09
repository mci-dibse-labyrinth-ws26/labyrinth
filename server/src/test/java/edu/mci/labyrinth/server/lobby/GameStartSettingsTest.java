package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.*;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.InvalidConfigException;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class GameStartSettingsTest {

    @Test
    @Tag("A-36")
    void usesDefaultSettings() {
        GameStartSettings settings = GameStartSettings.defaults(4);

        assertEquals(7, settings.rows());
        assertEquals(7, settings.cols());
        assertEquals(4, settings.maxPlayers());
        assertEquals(6, settings.treasuresPerPlayer());
        assertEquals(1800, settings.gameDurationInSeconds());
        assertEquals(3, settings.bonusSpawnInterval());
    }

    @Test
    @Tag("A-36")
    void preservesOmittedSettings() {
        StartGameMessage.Data request = new StartGameMessage.Data(
            new StartGameMessage.BoardSize(9, 9),
            null, null, null, null, null);

        GameStartSettings settings =
            GameStartSettings.defaults(4).withOverrides(request);

        assertEquals(
            new GameStartSettings(9, 9, 4, 6, 1800, 3),
            settings);
    }

    @Test
    @Tag("A-36")
    void appliesRequestedSettings() {
        StartGameMessage.Data request = new StartGameMessage.Data(
            new StartGameMessage.BoardSize(9, 11),
            3, 4, 3600, 30, 5);

        GameStartSettings settings =
            GameStartSettings.defaults(4).withOverrides(request);

        assertEquals(
            new GameStartSettings(9, 11, 3, 4, 3600, 5),
            settings);
    }

    @Test
    @Tag("V-15")
    @Tag("A-36")
    void usesActualPlayerCount() {
        GameConfig config =
            GameStartSettings.defaults(4).validateForPlayers(2);

        assertEquals(2, config.playerCount());
        assertEquals(12, config.totalTreasures());
    }

    @Test
    @Tag("V-15")
    void rejectsConfigurationWithTooManyPlayers() {
        GameStartSettings settings = GameStartSettings.defaults(2);

        assertThrows(InvalidConfigException.class,
            () -> settings.validateForPlayers(3));
    }

    @Test
    @Tag("A-21")
    void acceptsDeviatingTurnTimeoutWithoutChangingSettings() {
        StartGameMessage.Data request = new StartGameMessage.Data(
            new StartGameMessage.BoardSize(7, 7),
            null, null, null, 120, null);

        GameStartSettings defaults = GameStartSettings.defaults(4);

        assertEquals(defaults, defaults.withOverrides(request));
        assertEquals(30, GameStartSettings.TURN_TIMEOUT_IN_SECONDS);
    }
}
