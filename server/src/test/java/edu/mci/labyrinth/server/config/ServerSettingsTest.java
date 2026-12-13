package edu.mci.labyrinth.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ServerSettingsTest {

    @Test
    @Tag("F-201")
    void defaultsFollowPflichtenheft() {
        ServerSettings defaults = ServerSettings.DEFAULTS;

        assertEquals("Labyrinth Gruppe 6", defaults.serverName());
        assertEquals(9000, defaults.port());
        assertEquals("http://localhost:8080", defaults.directoryUrl());
        assertEquals(7, defaults.rows());
        assertEquals(7, defaults.cols());
        assertEquals(4, defaults.maxPlayers());
        assertEquals(6, defaults.treasuresPerPlayer());
        assertEquals(1800, defaults.gameDurationSeconds());
        assertEquals(3, defaults.bonusSpawnInterval());
        assertEquals(3, defaults.maxBonuses());
        assertTrue(defaults.autostart());
        assertEquals(60, defaults.lobbyCountdownSeconds());
        assertFalse(defaults.hasFixedSeed());
        assertEquals("unbegrenzt", ServerSettings.INVENTORY_SIZE);
    }

    @Test
    @Tag("NF-11")
    void writesRandomSeedAsEmptyText() {
        assertEquals("", ServerSettings.DEFAULTS.toValues().get(SettingKey.SEED));
    }

    @Test
    @Tag("F-202")
    void defaultsAreValid() {
        assertEquals(ServerSettings.DEFAULTS,
                SettingsValidator.validate(ServerSettings.DEFAULTS.toValues()).settings()
                        .orElseThrow());
    }

    @Test
    void toValuesContainsEverySetting() {
        assertEquals(SettingKey.values().length, ServerSettings.DEFAULTS.toValues().size());
    }

    @Test
    void rejectsMissingName() {
        assertThrows(NullPointerException.class, () -> new ServerSettings(null, 9000,
                "http://localhost:8080", 7, 7, 4, 6, 1800, 3, 3, true, 60, null));
    }
}
