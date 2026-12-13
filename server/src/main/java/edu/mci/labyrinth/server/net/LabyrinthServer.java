package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.Lobby;
import io.javalin.Javalin;
import io.javalin.websocket.WsContext;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * The game server's network entry point: a WebSocket endpoint at {@code ws://host:port/game}
 * (F-203), built on Javalin.
 *
 * <p>The server only passes WebSocket events on to the {@link ConnectionHandler}. Texts larger
 * than {@value #MAX_FRAME_BYTES} bytes are cut off by Jetty itself, so the handler can still
 * answer texts between 64 KiB and that limit with {@code INVALID_COMMAND} (V-01), while huge
 * texts cannot fill the memory.
 *
 * <p>Jetty closes connections without traffic after {@link #IDLE_TIMEOUT}. Players waiting in
 * the lobby send nothing, so the server pings every client every {@link #PING_INTERVAL}
 * (F-220); clients answer with a pong automatically and stay connected.
 */
public final class LabyrinthServer {

    /** Port of the game server unless configured otherwise (Pflichtenheft 6.6). */
    public static final int DEFAULT_PORT = 9000;

    /** Path of the WebSocket endpoint (F-203). */
    public static final String GAME_PATH = "/game";

    /** Interval of the WebSocket pings that keep idle connections open (F-220). */
    public static final Duration PING_INTERVAL = Duration.ofSeconds(10);

    /** Time without any traffic after which Jetty closes a connection. */
    public static final Duration IDLE_TIMEOUT = Duration.ofSeconds(30);

    /** Largest text Jetty accepts before closing the connection, twice the V-01 limit. */
    static final int MAX_FRAME_BYTES = 2 * MessageValidator.MAX_MESSAGE_BYTES;

    private final Javalin javalin;
    private final Runnable onStop;
    private final ConnectionHandler handler;

    private LabyrinthServer(Javalin javalin, Runnable onStop,
                            ConnectionHandler handler) {
        this.javalin = javalin;
        this.onStop = onStop;
        this.handler = handler;
    }

    /**
     * Starts a server with an empty lobby for four players, real time and its own scheduler.
     *
     * @param port the port to listen on; 0 picks a free port
     * @param serverVersion version reported in {@code SERVER_INFO}
     * @return the running server
     */
    public static LabyrinthServer start(int port, String serverVersion) {
        return start(port, new Lobby(4), serverVersion);
    }

    /**
     * Starts a server for the given lobby with real time and its own scheduler.
     *
     * <p>The caller keeps the lobby, for example to show it in the server window (F-205).
     *
     * @param port the port to listen on; 0 picks a free port
     * @param lobby the lobby players join
     * @param serverVersion version reported in {@code SERVER_INFO}
     * @return the running server
     */
    public static LabyrinthServer start(int port, Lobby lobby, String serverVersion) {
        ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler();
        ConnectionHandler handler = new ConnectionHandler(lobby, new MessageCodec(),
                InstantSource.system(), scheduler, serverVersion);
        return start(port, handler, PING_INTERVAL, IDLE_TIMEOUT, scheduler::close);
    }

    /**
     * Starts a server for the given lobby with the settings of the server window (F-201, A-20,
     * A-36), real time and its own scheduler.
     *
     * <p>Like {@link #start(int, Lobby, String)}, the server creates the scheduler itself and
     * closes it again in {@link #stop()}.
     *
     * @param port the port to listen on; 0 picks a free port
     * @param lobby the lobby players join
     * @param serverVersion version reported in {@code SERVER_INFO}
     * @param autoStartEnabled whether a game starts by itself after the lobby countdown (A-20)
     * @param lobbyCountdown time before the automatic start, 10 to 300 seconds (A-20)
     * @param defaultGameSettings settings for a game started without own values (A-36)
     * @return the running server
     */
    public static LabyrinthServer start(int port, Lobby lobby, String serverVersion,
            boolean autoStartEnabled, Duration lobbyCountdown,
            GameStartSettings defaultGameSettings) {
        ExecutorTaskScheduler scheduler = new ExecutorTaskScheduler();
        ConnectionHandler handler;
        try {
            handler = new ConnectionHandler(lobby, new MessageCodec(), InstantSource.system(),
                    scheduler, serverVersion, autoStartEnabled, lobbyCountdown,
                    defaultGameSettings);
        } catch (RuntimeException exception) {
            // The handler rejected the settings: close the scheduler, so no thread is left over.
            scheduler.close();
            throw exception;
        }
        return start(port, handler, PING_INTERVAL, IDLE_TIMEOUT, scheduler::close);
    }

    /**
     * Starts a server that passes all connections to the given handler.
     *
     * @param port the port to listen on; 0 picks a free port
     * @param handler handles connecting clients
     * @return the running server
     */
    public static LabyrinthServer start(int port, ConnectionHandler handler) {
        return start(port, handler, PING_INTERVAL, IDLE_TIMEOUT, () -> { });
    }

    /** Variant with shorter ping interval and idle timeout, for tests over a real network. */
    static LabyrinthServer start(int port, ConnectionHandler handler, Duration pingInterval,
            Duration idleTimeout) {
        return start(port, handler, pingInterval, idleTimeout, () -> { });
    }

    private static LabyrinthServer start(int port, ConnectionHandler handler,
            Duration pingInterval, Duration idleTimeout, Runnable onStop) {
        Objects.requireNonNull(handler, "Handler must not be null");
        Javalin javalin = Javalin.create(config -> {
            config.startup.showJavalinBanner = false;
            config.jetty.modifyWebSocketServletFactory(factory -> {
                factory.setMaxTextMessageSize(MAX_FRAME_BYTES);
                factory.setIdleTimeout(idleTimeout);
            });
            config.routes.ws(GAME_PATH, ws -> {
                ws.onConnect(ctx -> {
                    ctx.enableAutomaticPings(pingInterval.toMillis(), TimeUnit.MILLISECONDS);
                    handler.onConnect(new JavalinConnection(ctx));
                });
                ws.onMessage(ctx -> handler.onMessage(new JavalinConnection(ctx), ctx.message()));
                ws.onClose(ctx -> handler.onClose(new JavalinConnection(ctx)));
            });
        });
        javalin.start(port);
        return new LabyrinthServer(javalin, onStop, handler);
    }

    /**
     * Returns the port the server listens on.
     *
     * @return the port, also when 0 was requested
     */
    public int port() {
        return javalin.port();
    }

    /**
     * Starts a game on behalf of the local server operator (F-206, A-20).
     *
     * @return true if the game was started successfully
     */
    public boolean startGame() {
        return handler.startGameFromServer();
    }

    /**
     * Stops the server, closes all connections and ends its scheduler.
     */
    public void stop() {
        handler.shutdown();
        try {
            javalin.stop();
        } finally {
            onStop.run();
        }
    }

    /** Connects a Javalin WebSocket context to the {@link ClientConnection} interface. */
    private record JavalinConnection(WsContext ctx) implements ClientConnection {

        @Override
        public String id() {
            return ctx.sessionId();
        }

        @Override
        public void send(String text) {
            ctx.send(text);
        }

        @Override
        public void close(int status, String reason) {
            ctx.closeSession(status, reason);
        }
    }
}
