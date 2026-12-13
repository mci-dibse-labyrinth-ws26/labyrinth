package edu.mci.labyrinth.server.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests the configuration check without a window (F-201, F-202).
 */
@Tag("F-202")
class SettingsValidatorTest {

    private static ValidationResult validateWith(SettingKey key, String value) {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(key, value);
        return SettingsValidator.validate(values);
    }

    private static List<SettingKey> rejectedKeys(ValidationResult result) {
        return result.errors().stream().map(SettingsError::key).toList();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "SERVER_NAME           | ''",
        "SERVER_NAME           | '   '",
        "SERVER_NAME           | 123456789012345678901234567890123",
        "PORT                  | 1023",
        "PORT                  | 65536",
        "PORT                  | neun",
        "PORT                  | ''",
        "DIRECTORY_URL         | localhost:8080",
        "DIRECTORY_URL         | ftp://localhost",
        "DIRECTORY_URL         | http://",
        "DIRECTORY_URL         | 'http://local host'",
        "ROWS                  | 8",
        "ROWS                  | 1",
        "COLS                  | 17",
        "MAX_PLAYERS           | 1",
        "MAX_PLAYERS           | 5",
        "TREASURES_PER_PLAYER  | 0",
        "TREASURES_PER_PLAYER  | 7",
        "GAME_DURATION_SECONDS | 299",
        "GAME_DURATION_SECONDS | 7201",
        "GAME_DURATION_SECONDS | -1",
        "BONUS_SPAWN_INTERVAL  | 11",
        "BONUS_SPAWN_INTERVAL  | -1",
        "MAX_BONUSES           | 0",
        "MAX_BONUSES           | 6",
        "AUTOSTART             | ja",
        "LOBBY_COUNTDOWN_SECONDS | 9",
        "LOBBY_COUNTDOWN_SECONDS | 301",
        "SEED                  | abc",
        "SEED                  | 1.5",
        "SEED                  | 99999999999999999999",
    })
    void rejectsValueOutsideLimitsWithReason(SettingKey key, String value) {
        ValidationResult result = validateWith(key, value);

        assertFalse(result.isValid());
        assertEquals(List.of(key), rejectedKeys(result));
        assertFalse(result.errors().get(0).reason().isBlank());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "SERVER_NAME           | A",
        "SERVER_NAME           | 12345678901234567890123456789012",
        "PORT                  | 1024",
        "PORT                  | 65535",
        "DIRECTORY_URL         | https://directory.example.org/api",
        "ROWS                  | 15",
        "COLS                  | 9",
        "MAX_PLAYERS           | 2",
        "GAME_DURATION_SECONDS | 0",
        "GAME_DURATION_SECONDS | 300",
        "GAME_DURATION_SECONDS | 7200",
        "BONUS_SPAWN_INTERVAL  | 0",
        "BONUS_SPAWN_INTERVAL  | 10",
        "MAX_BONUSES           | 1",
        "MAX_BONUSES           | 5",
        "AUTOSTART             | FALSE",
        "LOBBY_COUNTDOWN_SECONDS | 10",
        "LOBBY_COUNTDOWN_SECONDS | 300",
        "SEED                  | ''",
        "SEED                  | 0",
        "SEED                  | -9223372036854775808",
        "SEED                  | 9223372036854775807",
    })
    void acceptsValueAtLimit(SettingKey key, String value) {
        assertTrue(validateWith(key, value).isValid());
    }

    @Test
    void trimsNameAndAddress() {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(SettingKey.SERVER_NAME, "  Gruppe 6  ");
        values.put(SettingKey.DIRECTORY_URL, " http://localhost:8080 ");

        ServerSettings settings = SettingsValidator.validate(values).settings().orElseThrow();

        assertEquals("Gruppe 6", settings.serverName());
        assertEquals("http://localhost:8080", settings.directoryUrl());
    }

    @Test
    @Tag("A-04")
    void allowsMoreTreasuresForFewerPlayers() {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(SettingKey.MAX_PLAYERS, "2");
        values.put(SettingKey.TREASURES_PER_PLAYER, "12");

        assertTrue(SettingsValidator.validate(values).isValid());
    }

    @Test
    @Tag("A-04")
    void rejectsMoreTreasuresThanFreeTiles() {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(SettingKey.ROWS, "3");
        values.put(SettingKey.COLS, "3");
        values.put(SettingKey.MAX_PLAYERS, "2");
        values.put(SettingKey.TREASURES_PER_PLAYER, "4");

        ValidationResult result = SettingsValidator.validate(values);

        assertEquals(List.of(SettingKey.TREASURES_PER_PLAYER), rejectedKeys(result));
        assertTrue(result.errors().get(0).reason().contains("3x3"));
    }

    @Test
    @Tag("A-04")
    void acceptsTreasuresThatFillAllFreeTiles() {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(SettingKey.ROWS, "3");
        values.put(SettingKey.COLS, "3");
        values.put(SettingKey.MAX_PLAYERS, "2");
        values.put(SettingKey.TREASURES_PER_PLAYER, "3");

        assertTrue(SettingsValidator.validate(values).isValid());
    }

    @Test
    @Tag("NF-11")
    void readsFixedSeed() {
        ServerSettings settings = validateWith(SettingKey.SEED, " 42 ").settings().orElseThrow();

        assertEquals(42L, settings.seed());
        assertTrue(settings.hasFixedSeed());
    }

    @Test
    @Tag("NF-11")
    void emptySeedMeansRandom() {
        ServerSettings settings = validateWith(SettingKey.SEED, "").settings().orElseThrow();

        assertNull(settings.seed());
        assertFalse(settings.hasFixedSeed());
    }

    @Test
    void reportsEveryRejectedValue() {
        Map<SettingKey, String> values = ServerSettings.DEFAULTS.toValues();
        values.put(SettingKey.PORT, "80");
        values.put(SettingKey.ROWS, "6");
        values.put(SettingKey.AUTOSTART, "");

        ValidationResult result = SettingsValidator.validate(values);

        assertEquals(List.of(SettingKey.PORT, SettingKey.ROWS, SettingKey.AUTOSTART),
                rejectedKeys(result));
    }

    @Test
    void reportsMissingValues() {
        ValidationResult result = SettingsValidator.validate(Map.of());

        assertFalse(result.isValid());
        assertTrue(rejectedKeys(result).contains(SettingKey.PORT));
        assertTrue(result.errors().stream().anyMatch(error -> error.reason().equals("fehlt")));
    }

    @Test
    void describesErrorWithLabel() {
        SettingsError error = validateWith(SettingKey.PORT, "80").errors().get(0);

        assertEquals("Port: muss zwischen 1024 und 65535 liegen", error.describe());
    }
}
