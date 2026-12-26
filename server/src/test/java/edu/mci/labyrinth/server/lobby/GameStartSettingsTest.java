package edu.mci.labyrinth.server.lobby;

import static org.junit.jupiter.api.Assertions.*;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.InvalidConfigException;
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
}
