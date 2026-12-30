package edu.mci.labyrinth.server.config;

/**
 * The settings of the game server, with their key in {@code server.properties} and their label
 * in the settings form.
 */
public enum SettingKey {

    /** Name shown in the directory. */
    SERVER_NAME("server.name", "Servername"),

    /** Port of the WebSocket endpoint. */
    PORT("server.port", "Port"),

    /** Address of the shared directory server. */
    DIRECTORY_URL("directory.url", "Verzeichnisadresse"),

    /** Address of the game server. */
    HOST("server.host", "Host-Adresse"),

    /** Number of rows of the board. */
    ROWS("game.rows", "Zeilen"),

    /** Number of columns of the board. */
    COLS("game.cols", "Spalten"),

    /** Number of seats in the lobby. */
    MAX_PLAYERS("game.maxPlayers", "Maximale Spielerzahl"),

    /** Treasure cards per player. */
    TREASURES_PER_PLAYER("game.treasuresPerPlayer", "Schätze je Spieler"),

    /** Playing time in seconds. */
    GAME_DURATION_SECONDS("game.durationSeconds", "Spielzeit (s)"),

    /** Rounds between two bonuses. */
    BONUS_SPAWN_INTERVAL("game.bonusSpawnInterval", "Bonusintervall (Runden)"),

    /** Bonuses on the board at the same time. */
    MAX_BONUSES("game.maxBonuses", "Maximale Bonusanzahl"),

    /** Whether the game starts by itself. */
    AUTOSTART("lobby.autostart", "Autostart"),

    /** Countdown before an automatic start. */
    LOBBY_COUNTDOWN_SECONDS("lobby.countdownSeconds", "Lobby-Countdown (s)");

    private final String key;
    private final String label;

    SettingKey(String key, String label) {
        this.key = key;
        this.label = label;
    }

    /**
     * Returns the key in {@code server.properties}.
     *
     * @return the property key, for example {@code server.port}
     */
    public String key() {
        return key;
    }

    /**
     * Returns the label shown in the settings form and in error messages.
     *
     * @return the German label, for example {@code Port}
     */
    public String label() {
        return label;
    }
}
