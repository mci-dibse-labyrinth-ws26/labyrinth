package edu.mci.labyrinth.server.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Settings of the game server that the game master enters in the server window (F-201).
 *
 * @param serverName name shown in the directory, 1 to 32 characters
 * @param port port of the WebSocket endpoint
 * @param directoryUrl address of the shared directory server, an http or https URL
 * @param rows number of rows, odd and between 3 and 15
 * @param cols number of columns, odd and between 3 and 15
 * @param maxPlayers number of seats in the lobby, 2 to 4
 * @param treasuresPerPlayer treasure cards per player (A-04)
 * @param gameDurationSeconds playing time in seconds, 0 for unlimited or 300 to 7200
 * @param bonusSpawnInterval rounds between two bonuses, 0 to 10, 0 for no bonuses (A-37)
 * @param maxBonuses bonuses on the board at the same time, 1 to 5
 * @param autostart whether the game starts by itself (A-20)
 * @param lobbyCountdownSeconds countdown before an automatic start, 10 to 300 seconds (A-20)
 * @param seed start value of all random decisions of a game, so a game can be repeated
 */
public record ServerSettings(
        String serverName,
        int port,
        String directoryUrl,
        int rows,
        int cols,
        int maxPlayers,
        int treasuresPerPlayer,
        int gameDurationSeconds,
        int bonusSpawnInterval,
        int maxBonuses,
        boolean autostart,
        int lobbyCountdownSeconds,
        Long seed) {

    /** Fixed turn time limit in seconds; not configurable */
    public static final int TURN_TIMEOUT_SECONDS = 30;

    /**
     * Number of bonuses a player may hold; fixed to unlimited, so the settings form shows it but
     * does not let anyone change it (Pflichtenheft 6.6, A-18).
     *
     * <p>The value is listed here on purpose, because F-201 asks for every parameter of 6.6. It
     * may be removed again: the deviation list for protocol 2.0.0 ("Bonusinventar und
     * Nutzungslimit") notes that the sources contradict each other on the inventory size, and
     * the groups still have to agree on it.
     */
    public static final String INVENTORY_SIZE = "unbegrenzt";

    /** Default values */
    public static final ServerSettings DEFAULTS = new ServerSettings(
            "Labyrinth Gruppe 6", 9000, "http://localhost:8080",
            7, 7, 4, 6, 1800, 3, 3, true, 60, null);

    /**
     * Checks that the text values are present. The seed may be {@code null}.
     *
     * @throws NullPointerException if the server name or directory address is null
     */
    public ServerSettings {
        Objects.requireNonNull(serverName, "Server name must not be null");
        Objects.requireNonNull(directoryUrl, "Directory URL must not be null");
    }

    /**
     * Returns whether every game uses the same configured seed.
     *
     * @return {@code true} if {@link #seed()} is set
     */
    public boolean hasFixedSeed() {
        return seed != null;
    }

    /**
     * Returns the settings as text values, keyed by {@link SettingKey#key()}.
     *
     * <p>This is the form used in {@code server.properties} and in the settings form;
     * {@link SettingsValidator#validate(Map)} reads it back. A random seed is an empty text.
     *
     * @return the values in the order of {@link SettingKey}
     */
    public Map<SettingKey, String> toValues() {
        Map<SettingKey, String> values = new LinkedHashMap<>();
        values.put(SettingKey.SERVER_NAME, serverName);
        values.put(SettingKey.PORT, Integer.toString(port));
        values.put(SettingKey.DIRECTORY_URL, directoryUrl);
        values.put(SettingKey.ROWS, Integer.toString(rows));
        values.put(SettingKey.COLS, Integer.toString(cols));
        values.put(SettingKey.MAX_PLAYERS, Integer.toString(maxPlayers));
        values.put(SettingKey.TREASURES_PER_PLAYER, Integer.toString(treasuresPerPlayer));
        values.put(SettingKey.GAME_DURATION_SECONDS, Integer.toString(gameDurationSeconds));
        values.put(SettingKey.BONUS_SPAWN_INTERVAL, Integer.toString(bonusSpawnInterval));
        values.put(SettingKey.MAX_BONUSES, Integer.toString(maxBonuses));
        values.put(SettingKey.AUTOSTART, Boolean.toString(autostart));
        values.put(SettingKey.LOBBY_COUNTDOWN_SECONDS, Integer.toString(lobbyCountdownSeconds));
        values.put(SettingKey.SEED, seed == null ? "" : Long.toString(seed));
        return values;
    }
}
