package edu.mci.labyrinth.server.config;

import edu.mci.labyrinth.core.GameConfig;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Checks the settings entered in the server window against the limits and
 * gives a reason for every rejected value (F-201, F-202).
 *
 * <p>The validator works on text values, exactly as they come from the settings form or from
 * {@code server.properties}, so the same check serves both. It needs no JavaFX and is tested
 * on its own.
 *
 * <p>The number of treasures is checked against the largest possible game, that is with
 * {@code maxPlayers} players: then every game the lobby allows can be set up (A-04).
 */
public final class SettingsValidator {

    /** Longest allowed server name. */
    public static final int MAX_NAME_LENGTH = 32;

    /** Lowest allowed port; lower ports need administrator rights. */
    public static final int MIN_PORT = 1024;

    /** Highest port number. */
    public static final int MAX_PORT = 65535;

    /** Shortest limited playing time in seconds; 0 means unlimited. */
    public static final int MIN_GAME_DURATION = 300;

    /** Longest playing time in seconds. */
    public static final int MAX_GAME_DURATION = 7200;

    /** Largest number of rounds between two bonuses. */
    public static final int MAX_BONUS_INTERVAL = 10;

    /** Smallest number of bonuses on the board at the same time. */
    public static final int MIN_BONUSES = 1;

    /** Largest number of bonuses on the board at the same time. */
    public static final int MAX_BONUSES = 5;

    /** Shortest lobby countdown in seconds. */
    public static final int MIN_COUNTDOWN = 10;

    /** Longest lobby countdown in seconds. */
    public static final int MAX_COUNTDOWN = 300;

    /** Start corners never carry a treasure (A-04). */
    private static final int START_CORNERS_WITHOUT_SPARE = 3;

    private SettingsValidator() {
    }

    /**
     * Validates all settings.
     *
     * @param values the text value of every setting; missing keys are reported as errors
     * @return the valid settings, or every rejected value with its reason
     */
    public static ValidationResult validate(Map<SettingKey, String> values) {
        Checker checker = new Checker(values);

        String name = checker.text(SettingKey.SERVER_NAME).strip();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            checker.reject(SettingKey.SERVER_NAME,
                    "muss 1 bis " + MAX_NAME_LENGTH + " Zeichen lang sein");
        }

        Integer port = checker.intInRange(SettingKey.PORT, MIN_PORT, MAX_PORT);
        String directoryUrl = checker.text(SettingKey.DIRECTORY_URL).strip();
        if (!isHttpUrl(directoryUrl)) {
            checker.reject(SettingKey.DIRECTORY_URL,
                    "muss eine Adresse wie http://localhost:8080 sein");
        }

        Integer rows = checker.boardSize(SettingKey.ROWS);
        Integer cols = checker.boardSize(SettingKey.COLS);
        Integer maxPlayers = checker.intInRange(SettingKey.MAX_PLAYERS,
                GameConfig.MIN_PLAYERS, GameConfig.MAX_PLAYERS);
        Integer treasures = checker.intInRange(SettingKey.TREASURES_PER_PLAYER,
                1, GameConfig.MAX_TREASURES);
        if (treasures != null && maxPlayers != null) {
            checkTreasureTotal(checker, treasures, maxPlayers, rows, cols);
        }

        Integer duration = checker.integer(SettingKey.GAME_DURATION_SECONDS);
        if (duration != null && duration != 0
                && (duration < MIN_GAME_DURATION || duration > MAX_GAME_DURATION)) {
            checker.reject(SettingKey.GAME_DURATION_SECONDS, "muss 0 (unbegrenzt) oder zwischen "
                    + MIN_GAME_DURATION + " und " + MAX_GAME_DURATION + " liegen");
        }

        Integer bonusInterval = checker.intInRange(SettingKey.BONUS_SPAWN_INTERVAL,
                0, MAX_BONUS_INTERVAL);
        Integer maxBonuses = checker.intInRange(SettingKey.MAX_BONUSES, MIN_BONUSES, MAX_BONUSES);
        Boolean autostart = checker.bool(SettingKey.AUTOSTART);
        Integer countdown = checker.intInRange(SettingKey.LOBBY_COUNTDOWN_SECONDS,
                MIN_COUNTDOWN, MAX_COUNTDOWN);
        Long seed = checker.optionalLong(SettingKey.SEED);

        if (!checker.errors.isEmpty()) {
            return new ValidationResult(Optional.empty(), checker.errors);
        }
        return new ValidationResult(Optional.of(new ServerSettings(name, port, directoryUrl,
                rows, cols, maxPlayers, treasures, duration, bonusInterval, maxBonuses,
                autostart, countdown, seed)), List.of());
    }

    private static void checkTreasureTotal(Checker checker, int treasures, int maxPlayers,
            Integer rows, Integer cols) {
        int total = treasures * maxPlayers;
        if (total > GameConfig.MAX_TREASURES) {
            checker.reject(SettingKey.TREASURES_PER_PLAYER, "höchstens "
                    + GameConfig.MAX_TREASURES / maxPlayers + " bei " + maxPlayers
                    + " Spielern, weil es nur " + GameConfig.MAX_TREASURES + " Schätze gibt");
        } else if (rows != null && cols != null
                && total > rows * cols - START_CORNERS_WITHOUT_SPARE) {
            checker.reject(SettingKey.TREASURES_PER_PLAYER, "zu viele für ein " + rows + "x"
                    + cols + "-Feld: " + maxPlayers + " Spieler mal " + treasures
                    + " Schätze sind mehr als " + (rows * cols - START_CORNERS_WITHOUT_SPARE)
                    + " freie Gänge");
        }
    }

    private static boolean isHttpUrl(String text) {
        try {
            URI uri = new URI(text);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    /** Reads single values and collects the errors. */
    private static final class Checker {

        private final Map<SettingKey, String> values;
        private final List<SettingsError> errors = new ArrayList<>();

        Checker(Map<SettingKey, String> values) {
            this.values = values;
        }

        String text(SettingKey key) {
            String value = values.get(key);
            return value == null ? "" : value;
        }

        void reject(SettingKey key, String reason) {
            errors.add(new SettingsError(key, reason));
        }

        Integer integer(SettingKey key) {
            String text = text(key).strip();
            if (text.isEmpty()) {
                reject(key, "fehlt");
                return null;
            }
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException exception) {
                reject(key, "muss eine ganze Zahl sein, war \"" + text + "\"");
                return null;
            }
        }

        Integer intInRange(SettingKey key, int min, int max) {
            Integer value = integer(key);
            if (value != null && (value < min || value > max)) {
                reject(key, "muss zwischen " + min + " und " + max + " liegen");
                return null;
            }
            return value;
        }

        Integer boardSize(SettingKey key) {
            Integer value = integer(key);
            if (value != null && !GameConfig.isValidBoardSize(value)) {
                reject(key, "muss ungerade sein und zwischen " + GameConfig.MIN_BOARD_SIZE
                        + " und " + GameConfig.MAX_BOARD_SIZE + " liegen");
                return null;
            }
            return value;
        }

        /** Reads a whole number that may be left empty; empty gives {@code null}. */
        Long optionalLong(SettingKey key) {
            String text = text(key).strip();
            if (text.isEmpty()) {
                return null;
            }
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException exception) {
                reject(key, "muss eine ganze Zahl sein oder leer bleiben (zufällig), war \""
                        + text + "\"");
                return null;
            }
        }

        Boolean bool(SettingKey key) {
            String text = text(key).strip();
            if ("true".equalsIgnoreCase(text)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(text)) {
                return Boolean.FALSE;
            }
            reject(key, "muss true oder false sein");
            return null;
        }
    }
}
