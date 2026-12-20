package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.codec.InvalidMessageException;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import java.net.ProtocolException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Protocol adapter of the client: connects to a game server at {@code ws://host:port/game}
 * with the WebSocket client of {@code java.net.http} (Pflichtenheft 4.1, A-28).
 *
 * <p>Text frames are decoded into {@link Message} records with the {@link MessageCodec} of the
 * protocol module, and commands are encoded the same way. Messages of an unknown type are
 * ignored (A-46). Messages that cannot be decoded are logged and dropped, so one faulty message
 * from a server of another group does not end the connection (F-314).
 *
 * <p>A message may arrive in several frames. The parts are collected only up to
 * {@value #MAX_MESSAGE_CHARS} characters; a server that sends more ends the connection, so it
 * cannot fill the memory of the client before decoding even starts.
 */
public final class WebSocketConnector implements ServerConnector {

    /** Path of the game endpoint on every server of the standard (F-203). */
    public static final String GAME_PATH = "/game";

    /** How long opening a connection may take before it counts as failed. */
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    /** How long closing waits for pending commands and the close frame. */
    static final Duration CLOSE_TIMEOUT = Duration.ofSeconds(2);

    /**
     * Longest message the client accepts, in characters. A game state of a 15 x 15 board with
     * four players is far smaller; the margin leaves room for servers that format their JSON
     * generously.
     */
    public static final int MAX_MESSAGE_CHARS = 1 << 20;

    private static final System.Logger LOG = System.getLogger(WebSocketConnector.class.getName());

    private final HttpClient http;
    private final int maxMessageChars;
    private final MessageCodec codec = new MessageCodec();

    /**
     * Creates a connector with its own HTTP client.
     */
    public WebSocketConnector() {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    }

    /**
     * Creates a connector that uses the given HTTP client.
     *
     * @param http client that opens the WebSocket connections
     */
    public WebSocketConnector(HttpClient http) {
        this(http, MAX_MESSAGE_CHARS);
    }

    /**
     * Creates a connector with a different message limit, for tests.
     *
     * @param http client that opens the WebSocket connections
     * @param maxMessageChars longest message accepted, in characters
     */
    WebSocketConnector(HttpClient http, int maxMessageChars) {
        this.http = Objects.requireNonNull(http, "HTTP client");
        if (maxMessageChars < 1) {
            throw new IllegalArgumentException("Message limit must be positive");
        }
        this.maxMessageChars = maxMessageChars;
    }

    @Override
    public CompletableFuture<ServerConnection> connect(ServerEntry server,
            ServerConnection.Listener listener) {
        Objects.requireNonNull(server, "Server");
        Objects.requireNonNull(listener, "Listener");
        URI uri;
        try {
            uri = gameUri(server);
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(e);
        }
        LOG.log(System.Logger.Level.INFO, "Connecting to {0}", uri);
        Connection connection = new Connection(codec, listener, maxMessageChars);
        return http.newWebSocketBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .buildAsync(uri, connection)
                .thenCompose(webSocket -> connection.opened);
    }

    /**
     * Returns the address of the game endpoint of a server.
     *
     * @param server the server
     * @return {@code ws://host:port/game}, with brackets around an IPv6 address
     * @throws IllegalArgumentException if host and port do not form a valid address
     */
    public static URI gameUri(ServerEntry server) {
        try {
            return new URI("ws", null, server.host(), server.port(), GAME_PATH, null, null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid server address " + server.address(), e);
        }
    }

    /**
     * One WebSocket connection: receives frames from {@code java.net.http} and sends commands.
     */
    static final class Connection implements ServerConnection, WebSocket.Listener {

        private final MessageCodec codec;
        private final ServerConnection.Listener listener;
        private final int maxMessageChars;
        private final StringBuilder pendingText = new StringBuilder();
        private final AtomicBoolean closed = new AtomicBoolean();
        private final Object sendLock = new Object();
        /** Completes after the listener heard about the open connection. */
        private final CompletableFuture<ServerConnection> opened = new CompletableFuture<>();

        private volatile WebSocket webSocket;
        /** Completes when the last command was handed to the network; guarded by sendLock. */
        private CompletableFuture<WebSocket> lastSend;

        Connection(MessageCodec codec, ServerConnection.Listener listener, int maxMessageChars) {
            this.codec = codec;
            this.listener = listener;
            this.maxMessageChars = maxMessageChars;
        }

        @Override
        public void onOpen(WebSocket socket) {
            webSocket = socket;
            synchronized (sendLock) {
                lastSend = CompletableFuture.completedFuture(socket);
            }
            listener.onOpen(this);
            opened.complete(this);
            socket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            // A message may arrive in several parts; only the last part completes it.
            if (data.length() > maxMessageChars - pendingText.length()) {
                pendingText.setLength(0);
                pendingText.trimToSize();
                onError(socket, new ProtocolException(
                        "Message from server is longer than " + maxMessageChars + " characters"));
                socket.abort();
                return null;
            }
            pendingText.append(data);
            if (last) {
                String text = pendingText.toString();
                pendingText.setLength(0);
                deliver(text);
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
            if (closed.compareAndSet(false, true)) {
                LOG.log(System.Logger.Level.INFO, "Server closed the connection: {0} {1}",
                        statusCode, reason);
                listener.onClose(statusCode, reason);
            }
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            if (closed.compareAndSet(false, true)) {
                LOG.log(System.Logger.Level.WARNING, "Connection failed: {0}", error.toString());
                listener.onError(error);
            }
        }

        @Override
        public void send(Message message) {
            Objects.requireNonNull(message, "Message");
            String json;
            try {
                json = codec.encode(message);
            } catch (InvalidMessageException e) {
                throw new IllegalArgumentException("Message cannot be encoded", e);
            }
            synchronized (sendLock) {
                if (closed.get() || lastSend == null) {
                    LOG.log(System.Logger.Level.DEBUG, "Dropping {0}, connection is closed",
                            message.getClass().getSimpleName());
                    return;
                }
                // java.net.http allows only one outstanding send, so the sends are chained.
                lastSend = lastSend.thenCompose(socket -> socket.sendText(json, true));
                lastSend.whenComplete((socket, failure) -> {
                    if (failure != null) {
                        onError(webSocket, failure);
                    }
                });
            }
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            WebSocket socket = webSocket;
            if (socket == null) {
                return;
            }
            CompletableFuture<WebSocket> previous;
            synchronized (sendLock) {
                previous = lastSend == null ? CompletableFuture.completedFuture(socket) : lastSend;
            }
            // Let pending commands such as DISCONNECT go out first, then say goodbye.
            previous.handle((ignored, failure) -> socket)
                    .thenCompose(open -> open.sendClose(WebSocket.NORMAL_CLOSURE, "Leaving"))
                    .orTimeout(CLOSE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                    .whenComplete((ignored, failure) -> {
                        if (failure != null) {
                            socket.abort();
                        }
                    });
        }

        private void deliver(String text) {
            if (closed.get()) {
                return;
            }
            Message message;
            try {
                message = codec.decode(text);
            } catch (MessageCodec.UnknownMessageTypeException e) {
                LOG.log(System.Logger.Level.DEBUG, "Ignoring message of unknown type {0}",
                        e.getType());
                return;
            } catch (InvalidMessageException e) {
                LOG.log(System.Logger.Level.WARNING, "Ignoring invalid message from server: {0}",
                        e.getMessage());
                return;
            }
            listener.onMessage(message);
        }
    }
}
