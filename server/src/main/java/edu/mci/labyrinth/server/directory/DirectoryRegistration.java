package edu.mci.labyrinth.server.directory;

import edu.mci.labyrinth.protocol.directory.HeartbeatServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerRequest;
import edu.mci.labyrinth.protocol.directory.RegisterServerResponse;
import edu.mci.labyrinth.protocol.directory.ServerStatus;
import edu.mci.labyrinth.server.lobby.Lobby;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the game server registered in the shared directory while it runs (F-101 to F-103,
 * F-105).
 *
 * <p>After {@link #start()} a background thread runs {@link #sendHeartbeat()} right away and then
 * every {@value #HEARTBEAT_SECONDS} seconds:
 * <ul>
 *   <li>not registered yet: register ({@code POST}, F-101) and send the state right away,</li>
 *   <li>registered: send state and players ({@code PUT .../heartbeat}, F-102),</li>
 *   <li>heartbeat answered with {@code 404}: register again (F-102).</li>
 * </ul>
 * If the directory is not reachable, the game server keeps running and the problem is written
 * to the game log as a warning (F-105); the next heartbeat simply tries again. Once the
 * directory answers again, an info entry says so. {@link #stop()}
 * unregisters the server ({@code DELETE}, F-103).
 */
public final class DirectoryRegistration {

    /** Seconds between two heartbeats, as fixed by the standard. */
    public static final int HEARTBEAT_SECONDS = 10;

    /** The directory accepts at most this many current players. */
    private static final int MAX_REPORTED_PLAYERS = 4;

    private static final Logger LOG = LoggerFactory.getLogger(DirectoryRegistration.class);

    private final DirectoryClient client;
    private final Lobby lobby;
    private final String serverName;
    private final String host;
    private final int port;

    /** Thread that sends the heartbeats; {@code null} before {@link #start()}. */
    private ScheduledExecutorService scheduler;

    /** Id from the directory; {@code null} while the server is not registered. */
    private String serverId;

    /**
     * Whether the last request reached the directory. Used to log a change only once: one
     * warning when it fails, one info when it works again, nothing every 10 seconds.
     */
    private boolean directoryReachable = true;

    /**
     * Creates the registration; nothing is sent before {@link #start()}.
     *
     * @param client     sends the HTTP requests to the directory
     * @param lobby      source of the current state and number of players
     * @param serverName name shown in the server list
     * @param host       address under which clients reach this server
     * @param port       port of the WebSocket endpoint
     */
    public DirectoryRegistration(DirectoryClient client, Lobby lobby, String serverName,
            String host, int port) {
        this.client = Objects.requireNonNull(client, "Client must not be null");
        this.lobby = Objects.requireNonNull(lobby, "Lobby must not be null");
        this.serverName = Objects.requireNonNull(serverName, "Server name must not be null");
        this.host = Objects.requireNonNull(host, "Host must not be null");
        this.port = port;
    }

    /**
     * Starts the background thread that registers the server and sends the heartbeats.
     *
     * <p>Returns at once, so a slow or missing directory never delays the start of the game
     * server.
     */
    public synchronized void start() {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(new DaemonThreadFactory());

        // "this::sendHeartbeat" is a method reference. It is short for an object whose run()
        // method calls sendHeartbeat()
        scheduler.scheduleAtFixedRate(this::sendHeartbeat, 0, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Does the work of one heartbeat: registers if needed, otherwise sends the state.
     *
     * <p>Called by the background thread every {@value #HEARTBEAT_SECONDS} seconds; tests call
     * it directly instead of waiting. Never throws: an exception would silently stop all further
     * heartbeats of the scheduler.
     */
    public synchronized void sendHeartbeat() {
        try {
            if (serverId == null) {
                register();
            } else {
                boolean known = client.heartbeat(serverId, currentState());
                if (!known) {
                    LOG.info("Directory no longer knows server {}, registering again", serverId);
                    serverId = null;
                    register();
                }
            }
            reportReachable();
        } catch (DirectoryException exception) {
            reportProblem(exception);
        } catch (RuntimeException exception) {
            // Unexpected programming error: log it, but keep the heartbeat running.
            LOG.error("Unexpected error while talking to the directory", exception);
        }
    }

    /**
     * Stops the heartbeats and unregisters the server (F-103).
     *
     * <p>Safe to call more than once, for example from the shutdown hook and from the server
     * window. Errors are only logged, so the game server can always shut down.
     */
    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        if (serverId == null) {
            return;
        }
        try {
            client.unregister(serverId);
            LOG.info("Unregistered from the directory");
        } catch (DirectoryException exception) {
            LOG.warn("Could not unregister from the directory: {}", exception.getMessage());
        }
        serverId = null;
    }

    /**
     * Returns the id the directory gave this server.
     *
     * @return the id, or {@code null} while the server is not registered
     */
    public synchronized String serverId() {
        return serverId;
    }

    /**
     * Registers the server, remembers its id (F-101) and sends the current state at once.
     *
     * <p>After the registration the directory lists the server as {@code UNKNOWN}. A client that
     * filters the list with {@code ?status=LOBBY} would not see it until the next heartbeat, up
     * to 10 seconds later. The extra heartbeat right after the registration avoids that gap.
     */
    private void register() throws DirectoryException {
        RegisterServerRequest request = new RegisterServerRequest(serverName, host, port,
                lobby.maxPlayers());
        RegisterServerResponse response = client.register(request);
        serverId = response.serverId();
        LOG.info("Registered in the directory as \"{}\" at {}:{} (id {})", serverName, host, port,
                serverId);

        // Replace UNKNOWN with the real state right away. If this heartbeat fails, the regular
        // heartbeat in 10 seconds simply tries again.
        client.heartbeat(serverId, currentState());
    }

    /**
     * Builds the heartbeat body from the lobby.
     */
    private HeartbeatServerRequest currentState() {
        ServerStatus status;
        if (lobby.isGameRunning()) {
            status = ServerStatus.RUNNING;
        } else {
            status = ServerStatus.LOBBY;
        }
        int players = Math.min(lobby.members().size(), MAX_REPORTED_PLAYERS);
        return new HeartbeatServerRequest(status, players, lobby.maxPlayers());
    }

    /**
     * Writes an info entry to the game log when the directory answers again after an outage.
     */
    private void reportReachable() {
        if (!directoryReachable) {
            LOG.info("Directory reachable again");
        }
        directoryReachable = true;
    }

    /**
     * Writes a warning to the game log, but only when the directory was reachable before, so
     * an outage gives one entry instead of one every 10 seconds (F-105).
     */
    private void reportProblem(DirectoryException exception) {
        if (directoryReachable) {
            LOG.warn("Directory not available, the server keeps running without it: {}",
                    exception.getMessage());
        }
        directoryReachable = false;
    }

    /**
     * Creates the heartbeat thread as a daemon thread, so it never keeps the program alive
     * after everything else has ended.
     */
    private static final class DaemonThreadFactory implements ThreadFactory {

        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "directory-heartbeat");
            thread.setDaemon(true);
            return thread;
        }
    }
}
