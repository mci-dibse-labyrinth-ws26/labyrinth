package edu.mci.labyrinth.server;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.lobby.Lobby;
import edu.mci.labyrinth.server.net.LabyrinthServer;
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
     * @param settings validated settings; the port and the number of seats are used right away
     * @param serverVersion version reported in {@code SERVER_INFO}
     * @return the running server
     */
    public static GameServer start(ServerSettings settings, String serverVersion) {
        return start(settings, settings.port(), serverVersion);
    }

    /**
     * Starts the server: creates the lobby, starts the network part on the given port
     * and logs the configuration.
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
        LabyrinthServer network = LabyrinthServer.start(port, lobby, serverVersion);
        LOG.info("Server \"{}\" {} started on port {}", settings.serverName(), serverVersion,
                network.port());
        LOG.info("Configuration: board {}x{}, {} seats, {} treasures per player, game time {} s,"
                        + " turn time {} s, bonus every {} rounds (at most {}), autostart {},"
                        + " lobby countdown {} s, seed {}, directory {}",
                settings.rows(), settings.cols(), settings.maxPlayers(),
                settings.treasuresPerPlayer(), settings.gameDurationSeconds(),
                ServerSettings.TURN_TIMEOUT_SECONDS, settings.bonusSpawnInterval(),
                settings.maxBonuses(), settings.autostart(), settings.lobbyCountdownSeconds(),
                settings.hasFixedSeed() ? settings.seed() : "random per game",
                settings.directoryUrl());
        return new GameServer(settings, lobby, network);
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
     * Starts a game on behalf of the game master (F-206).
     *
     * <p>The lobby is closed for new players. Setting up the board and informing the clients
     * with {@code GAME_STARTED} follows with the game session.
     *
     * @throws IllegalStateException if fewer than two players are in the lobby or a game is
     *     already running
     */
    public void startGame() {
        synchronized (lobby) {
            if (!canStart()) {
                throw new IllegalStateException("A game needs at least " + GameConfig.MIN_PLAYERS
                        + " players and no running game");
            }
            lobby.setGameRunning(true);
        }
        LOG.info("Game started by the game master with {} players: board {}x{}, {} treasures"
                        + " per player", lobby.members().size(), settings.rows(),
                settings.cols(), settings.treasuresPerPlayer());
    }

    /**
     * Stops the server and closes all connections.
     */
    public void stop() {
        network.stop();
        LOG.info("Server stopped");
    }
}
