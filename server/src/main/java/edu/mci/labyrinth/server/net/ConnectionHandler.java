package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.protocol.codec.InvalidMessageException;
import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.server.lobby.Lobby;
import edu.mci.labyrinth.server.lobby.LobbyMember;
import edu.mci.labyrinth.server.lobby.LoginRejectedException;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles connecting clients up to the lobby: server information, login and leaving
 * (Pflichtenheft 4.4, adapter layer).
 *
 * <p>For every incoming text the rate is checked first (V-17), then the message itself (V-01).
 * {@code CONNECT} lets the client join the {@link Lobby} (V-16, F-204); it must arrive within
 * 10 seconds after connecting, and a second {@code CONNECT} on the same connection is rejected
 * (A-47). {@code DISCONNECT} and a closed connection free the seat (A-40). After more than
 * {@value #MAX_REJECTIONS} rejected messages the connection is closed (Pflichtenheft 9.6).
 *
 * <p>This class is the only place that translates between protocol messages and the lobby
 * (AE-4). It does not depend on the WebSocket library; {@link LabyrinthServer} connects it.
 */
public final class ConnectionHandler {

    /** Rejected messages a connection may send before the server closes it (9.6). */
    public static final int MAX_REJECTIONS = 50;

    /** Time a client has after connecting to send {@code CONNECT} (A-47). */
    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

    /** Greeting sent with {@code SERVER_INFO}. */
    static final String MOTD = "Willkommen beim Labyrinth-Server der Gruppe 6";

    private static final Logger LOG = LoggerFactory.getLogger(ConnectionHandler.class);

    private final Lobby lobby;
    private final MessageCodec codec;
    private final MessageValidator validator;
    private final InstantSource clock;
    private final TaskScheduler scheduler;
    private final Duration connectTimeout;
    private final String serverVersion;
    private final Map<String, ClientSession> sessions = new ConcurrentHashMap<>();

    /**
     * Creates a handler for the given lobby.
     *
     * @param lobby the lobby players join
     * @param codec converts between JSON text and protocol messages
     * @param clock source of the current time for {@code serverTime} and the rate limit
     * @param scheduler runs the {@code CONNECT} deadline
     * @param serverVersion version reported in {@code SERVER_INFO}
     */
    public ConnectionHandler(Lobby lobby, MessageCodec codec, InstantSource clock,
            TaskScheduler scheduler, String serverVersion) {
        this(lobby, codec, clock, scheduler, CONNECT_TIMEOUT, serverVersion);
    }

    /** Variant with a shorter deadline, for tests over a real network. */
    ConnectionHandler(Lobby lobby, MessageCodec codec, InstantSource clock,
            TaskScheduler scheduler, Duration connectTimeout, String serverVersion) {
        this.lobby = Objects.requireNonNull(lobby, "Lobby must not be null");
        this.codec = Objects.requireNonNull(codec, "Codec must not be null");
        this.clock = Objects.requireNonNull(clock, "Clock must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "Scheduler must not be null");
        this.connectTimeout = Objects.requireNonNull(connectTimeout, "Timeout must not be null");
        this.serverVersion = Objects.requireNonNull(serverVersion, "Version must not be null");
        this.validator = new MessageValidator(codec);
    }

    /**
     * Registers a new connection, sends {@code SERVER_INFO} right away (F-203) and starts the
     * deadline for {@code CONNECT} (A-47).
     *
     * @param connection the new connection
     */
    public void onConnect(ClientConnection connection) {
        ClientSession session = new ClientSession(connection, clock);
        synchronized (session) {
            sessions.put(connection.id(), session);
            send(connection, new ServerInfoMessage(new ServerInfoMessage.Data(
                    serverVersion, clock.instant().toString(), MOTD)));
            session.setConnectDeadline(
                    scheduler.schedule(() -> onConnectDeadline(session), connectTimeout));
        }
    }

    /**
     * Processes a text received from a connection.
     *
     * @param connection the sending connection
     * @param text the received text
     */
    public void onMessage(ClientConnection connection, String text) {
        ClientSession session = sessions.get(connection.id());
        if (session == null) {
            return;
        }
        synchronized (session) {
            process(session, text);
        }
    }

    /**
     * Forgets a closed connection and frees its seat in the lobby (A-40).
     *
     * @param connection the closed connection
     */
    public void onClose(ClientConnection connection) {
        ClientSession session = sessions.remove(connection.id());
        if (session != null) {
            synchronized (session) {
                session.cancelConnectDeadline();
                leaveLobby(session);
            }
        }
    }

    private void onConnectDeadline(ClientSession session) {
        synchronized (session) {
            if (!session.isLoggedIn() && sessions.containsKey(session.connection().id())) {
                LOG.warn("Closing {}: no CONNECT within {} s", session.connection().id(),
                        connectTimeout.toSeconds());
                session.connection().close(ClientConnection.POLICY_VIOLATION,
                        "No CONNECT within " + connectTimeout.toSeconds() + " s");
            }
        }
    }

    private void process(ClientSession session, String text) {
        if (!session.rateLimiter().tryAcquire()) {
            reject(session, ErrorCode.INVALID_COMMAND, MessageValidator.UNKNOWN_TYPE,
                    "Too many messages, at most " + MessageRateLimiter.MAX_MESSAGES_PER_SECOND
                            + " per second");
            return;
        }

        Message command;
        try {
            command = validator.validate(text);
        } catch (InvalidCommandException exception) {
            reject(session, ErrorCode.INVALID_COMMAND, exception.correlationType(),
                    exception.getMessage());
            return;
        }

        if (command instanceof ConnectMessage connect) {
            handleConnect(session, connect);
        } else if (command instanceof DisconnectMessage) {
            leaveLobby(session);
            session.connection().close(ClientConnection.NORMAL_CLOSURE, "Disconnected");
        } else if (!session.isLoggedIn()) {
            reject(session, ErrorCode.PLAYER_NOT_CONNECTED, MessageValidator.typeOf(command),
                    "Send CONNECT first");
        } else {
            // Lobby and game commands follow in AIP6-34 and AIP6-35.
            reject(session, ErrorCode.GENERAL_ERROR, MessageValidator.typeOf(command),
                    "Not supported yet");
        }
    }

    private void handleConnect(ClientSession session, ConnectMessage connect) {
        if (session.isLoggedIn()) {
            reject(session, ErrorCode.INVALID_COMMAND, "CONNECT",
                    "This connection is already logged in");
            return;
        }

        String username = connect.data().username();
        LobbyMember member;
        try {
            member = lobby.join(username);
        } catch (LoginRejectedException exception) {
            reject(session, errorCodeFor(exception.reason()), "CONNECT", exception.getMessage());
            return;
        }

        session.logIn(member);
        session.cancelConnectDeadline();
        LOG.info("Player {} joined as {}", member.username(), member.color());
        send(session.connection(), new ConnectAckMessage(new ConnectAckMessage.Data(
                member.playerId(),
                member.username(),
                PlayerColor.valueOf(member.color().name()),
                lobby.isAdmin(member.playerId()),
                member.identifierToken())));
    }

    private void leaveLobby(ClientSession session) {
        if (session.isLoggedIn()) {
            LobbyMember member = session.member();
            lobby.leave(member.playerId());
            session.logOut();
            LOG.info("Player {} left the lobby", member.username());
        }
    }

    private void reject(ClientSession session, ErrorCode code, String correlationType,
            String message) {
        LOG.warn("Rejected {} from {}: {} ({})", correlationType, session.connection().id(),
                code, message);
        send(session.connection(),
                new ErrorMessage(new ErrorMessage.Data(code, correlationType, message)));

        if (session.countRejection() > MAX_REJECTIONS) {
            LOG.warn("Closing {} after more than {} rejected messages",
                    session.connection().id(), MAX_REJECTIONS);
            leaveLobby(session);
            session.connection().close(ClientConnection.POLICY_VIOLATION,
                    "Too many rejected messages");
        }
    }

    private static ErrorCode errorCodeFor(LoginRejectedException.Reason reason) {
        return switch (reason) {
            case GAME_ALREADY_STARTED -> ErrorCode.GAME_ALREADY_STARTED;
            case LOBBY_FULL -> ErrorCode.LOBBY_FULL;
            case USERNAME_TAKEN -> ErrorCode.USERNAME_TAKEN;
            case INVALID_USERNAME -> ErrorCode.INVALID_COMMAND;
        };
    }

    private void send(ClientConnection connection, Message message) {
        try {
            connection.send(codec.encode(message));
        } catch (InvalidMessageException exception) {
            throw new IllegalStateException("Server message could not be encoded", exception);
        }
    }
}
