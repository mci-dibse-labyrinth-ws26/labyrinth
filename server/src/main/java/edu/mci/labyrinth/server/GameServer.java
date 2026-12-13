package edu.mci.labyrinth.server;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.Lobby;
import edu.mci.labyrinth.server.net.LabyrinthServer;
import java.time.Duration;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A running game server: the settings it was started with, its lobby and its WebSocket
 * endpoint.
 *
 * <p>Both the server window and the headless mode start the server through this class, so they
 * behave the same. The window uses {@link #lobby()} to show the players (F-205) and
 * {@link #startGame()} for the start button of the game master (F-206).
 */
public final class GameServer {

    private static final Logger LOG = LoggerFactory.getLogger(GameServer.class);
    private final ServerSettings settings;
    private final Lobby lobby;
    private final LabyrinthServer network;

    private GameServer(ServerSettings settings, Lobby lobby, LabyrinthServer network) {
        this.settings = settings;
        this.lobby = lobby;
        this.network = network;
    }

    /**
     * Starts the server with the given settings and logs them (F-232).
     *
     * @param settings validated settings, passed on to the network part
     * @param serverVersion version reported in {@code SERVER_INFO}
     * @return the running server
     */
    public static GameServer start(ServerSettings settings, String serverVersion) {
        return start(settings, settings.port(), serverVersion);
    }

    /**
     * Starts the server: creates the lobby, starts the network part on the given port with the
     * settings from the server window and logs the configuration.
     *
     * <p>The network part gets the autostart switch, the lobby countdown and the default values
     * for a game (A-20, A-36). A game started without own values uses these defaults.
     *
     * <p>Same as {@link #start(ServerSettings, String)}, but with an explicit port.
     * Tests pass {@code 0}, so the operating system picks any free port.
     *
     * @param settings      the validated server settings
     * @param port          the port to listen on; {@code 0} for any free port
     * @param serverVersion the version sent to clients
     * @return the running server
     */
    static GameServer start(ServerSettings settings, int port, String serverVersion) {
        Objects.requireNonNull(settings, "Settings must not be null");
        Lobby lobby = new Lobby(settings.maxPlayers());
        Duration lobbyCountdown = Duration.ofSeconds(settings.lobbyCountdownSeconds());
        GameStartSettings defaultGameSettings = toGameStartSettings(settings);
        LabyrinthServer network = LabyrinthServer.start(port, lobby, serverVersion,
                settings.autostart(), lobbyCountdown, defaultGameSettings);
        LOG.info("Server \"{}\" {} started on port {}", settings.serverName(), serverVersion,
                network.port());
        LOG.info("Configuration: board {}x{}, {} seats, {} treasures per player, game time {} s,"
                        + " turn time {} s, bonus every {} rounds (at most {}), autostart {},"
                        + " lobby countdown {} s, directory {}",
                settings.rows(), settings.cols(), settings.maxPlayers(),
                settings.treasuresPerPlayer(), settings.gameDurationSeconds(),
                ServerSettings.TURN_TIMEOUT_SECONDS, settings.bonusSpawnInterval(),
                settings.maxBonuses(), settings.autostart(), settings.lobbyCountdownSeconds(),
                settings.directoryUrl());
        return new GameServer(settings, lobby, network);
    }

    /**
     * Converts the settings of the server window into the default values for a game (A-36).
     *
     * <p>Only the values of a single game are taken over. The server name, port, directory,
     * autostart and countdown belong to the server; the number of bonuses on the board is not
     * used by the game yet.
     *
     * @param settings the validated server settings
     * @return the default values for a game started without own values
     */
    static GameStartSettings toGameStartSettings(ServerSettings settings) {
        return new GameStartSettings(
                settings.rows(),
                settings.cols(),
                settings.maxPlayers(),
                settings.treasuresPerPlayer(),
                settings.gameDurationSeconds(),
                settings.bonusSpawnInterval());
    }

    /**
     * Returns the settings the server was started with.
     *
     * @return the settings
     */
    public ServerSettings settings() {
        return settings;
    }

    /**
     * Returns the lobby of the server.
     *
     * @return the lobby
     */
    public Lobby lobby() {
        return lobby;
    }

    /**
     * Returns the port the server listens on.
     *
     * @return the port
     */
    public int port() {
        return network.port();
    }

    /**
     * Checks whether the game master may start a game: at least two players are in the lobby
     * and no game is running (F-206).
     *
     * @return {@code true} if a game can be started
     */
    public boolean canStart() {
        return canStart(lobby.members().size(), lobby.isGameRunning());
    }

    /**
     * Checks the start condition of F-206 for the given lobby state.
     *
     * @param playerCount number of players in the lobby
     * @param gameRunning whether a game is already running
     * @return {@code true} if a game can be started
     */
    public static boolean canStart(int playerCount, boolean gameRunning) {
        return !gameRunning && playerCount >= GameConfig.MIN_PLAYERS;
    }

    /**
     * Starts a game on behalf of the game master (F-206, A-20).
     *
     * <p>The network part checks the configuration (V-15), sets up the board, closes the lobby
     * and sends {@code GAME_STARTED} to all players. If the start is rejected, for example with
     * fewer than two players or a running game, it writes the reason as a warning into the game
     * log and nothing changes.
     *
     * @return {@code true} if the game was started, {@code false} if the start was rejected
     */
    public boolean startGame() {
        boolean started = network.startGame();
        if (started) {
            LOG.info("Game started by the game master with {} players", lobby.members().size());
        }
        return started;
    }

    /**
     * Stops the server and closes all connections.
     */
    public void stop() {
        network.stop();
        LOG.info("Server stopped");
    }
}
