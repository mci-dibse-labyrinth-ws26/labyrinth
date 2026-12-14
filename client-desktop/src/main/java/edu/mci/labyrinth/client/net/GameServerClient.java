package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.Push;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The client's side of the conversation with one game server: login, lobby and the running
 * game (F-303, F-304, F-306, UC-04, UC-06, Pflichtenheft 9.7).
 *
 * <p>After the connection is open the server sends {@code SERVER_INFO}; the client answers at
 * once with {@code CONNECT} and the user name. {@code CONNECT_ACK} completes the login, and
 * from then on every {@code LOBBY_STATE} replaces the list of players. Rejections arrive as
 * {@code ERROR} and are shown with {@link ErrorTexts} (F-308).
 *
 * <p>Once the game has started the client keeps the last complete game state
 * ({@code GAME_STATE_UPDATE}), the own next treasure ({@code NEXT_TREASURE}) and the result
 * ({@code GAME_OVER}), and sends the moves of the own player. The difference between the clock
 * of the server ({@code serverTime} of {@code SERVER_INFO}) and the own clock is kept, so
 * remaining times can be shown correctly (A-39).
 *
 * <p>The client outlives the screens: each view model reads its properties and calls its
 * methods. All properties change on the thread of the executor given to the constructor, which
 * is the JavaFX thread in the application. Events of a connection that was replaced or closed
 * by the client are ignored.
 */
public final class GameServerClient {

    /** Where the client stands in the login and lobby flow. */
    public enum State {

        /** No connection to a game server. */
        DISCONNECTED,

        /** The connection is being opened; the client waits for {@code SERVER_INFO}. */
        CONNECTING,

        /** {@code CONNECT} was sent; the client waits for {@code CONNECT_ACK}. */
        LOGGING_IN,

        /** Logged in and waiting in the lobby. */
        IN_LOBBY,

        /** The game has started ({@code GAME_STARTED}); also after {@code GAME_OVER}. */
        IN_GAME
    }

    private static final System.Logger LOG = System.getLogger(GameServerClient.class.getName());

    private final ServerConnector connector;
    private final Executor uiThread;
    private final InstantSource clock;

    private final ReadOnlyObjectWrapper<State> state = new ReadOnlyObjectWrapper<>(
            State.DISCONNECTED);
    private final ReadOnlyStringWrapper errorMessage = new ReadOnlyStringWrapper("");
    private final ReadOnlyObjectWrapper<ConnectAckMessage.Data> login =
            new ReadOnlyObjectWrapper<>();
    private final ObservableList<LobbyPlayer> lobbyPlayers = FXCollections.observableArrayList();
    private final ObservableList<LobbyPlayer> readOnlyLobbyPlayers =
            FXCollections.unmodifiableObservableList(lobbyPlayers);
    private final ReadOnlyBooleanWrapper canStart = new ReadOnlyBooleanWrapper(false);
    private final ReadOnlyObjectWrapper<GameStartedMessage.Data> gameStart =
            new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<GameStateUpdateMessage.Data> gameState =
            new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<NextTreasureMessage.Data> nextTreasure =
            new ReadOnlyObjectWrapper<>();
    private final ReadOnlyObjectWrapper<GameOverMessage.Data> gameOver =
            new ReadOnlyObjectWrapper<>();
    private final List<Consumer<Message>> messageListeners = new CopyOnWriteArrayList<>();

    /** The connection attempt whose events count; {@code null} without connection. */
    private Attempt current;

    /** Server time minus own time, measured with {@code SERVER_INFO} (A-39). */
    private Duration serverClockOffset = Duration.ZERO;

    /**
     * Creates a client without connection that uses the system clock.
     *
     * @param connector opens the connections, in the application a {@link WebSocketConnector}
     * @param uiThread runs the handling of network events, in the application
     *     {@code Platform::runLater}
     */
    public GameServerClient(ServerConnector connector, Executor uiThread) {
        this(connector, uiThread, Clock.systemUTC());
    }

    /**
     * Creates a client without connection.
     *
     * @param connector opens the connections, in the application a {@link WebSocketConnector}
     * @param uiThread runs the handling of network events, in the application
     *     {@code Platform::runLater}
     * @param clock own clock, compared with the time of the server (A-39)
     */
    public GameServerClient(ServerConnector connector, Executor uiThread, InstantSource clock) {
        this.connector = Objects.requireNonNull(connector, "Connector");
        this.uiThread = Objects.requireNonNull(uiThread, "UI thread");
        this.clock = Objects.requireNonNull(clock, "Clock");
    }

    /**
     * Returns where the client stands in the login and lobby flow.
     *
     * @return read-only property of the state
     */
    public ReadOnlyObjectProperty<State> stateProperty() {
        return state.getReadOnlyProperty();
    }

    /**
     * Returns the message of the last error, for example a rejected login or a lost connection
     * (F-308).
     *
     * @return read-only property, empty if there is nothing to report
     */
    public ReadOnlyStringProperty errorMessageProperty() {
        return errorMessage.getReadOnlyProperty();
    }

    /**
     * Returns the own player as confirmed by {@code CONNECT_ACK}.
     *
     * @return read-only property, {@code null} until the login succeeded
     */
    public ReadOnlyObjectProperty<ConnectAckMessage.Data> loginProperty() {
        return login.getReadOnlyProperty();
    }

    /**
     * Returns the players in the lobby in join order, as sent with the last
     * {@code LOBBY_STATE} and updated by {@code PLAYER_UPDATED} (F-304).
     *
     * @return unmodifiable observable list
     */
    public ObservableList<LobbyPlayer> lobbyPlayers() {
        return readOnlyLobbyPlayers;
    }

    /**
     * Returns whether the server would start the game now ({@code canStart} of
     * {@code LOBBY_STATE}).
     *
     * @return read-only property
     */
    public ReadOnlyBooleanProperty canStartProperty() {
        return canStart.getReadOnlyProperty();
    }

    /**
     * Returns the data of {@code GAME_STARTED}.
     *
     * @return read-only property, {@code null} until the game has started
     */
    public ReadOnlyObjectProperty<GameStartedMessage.Data> gameStartProperty() {
        return gameStart.getReadOnlyProperty();
    }

    /**
     * Returns the last complete game state sent with {@code GAME_STATE_UPDATE} (F-305).
     *
     * @return read-only property, {@code null} until the first state of the game arrived
     */
    public ReadOnlyObjectProperty<GameStateUpdateMessage.Data> gameStateProperty() {
        return gameState.getReadOnlyProperty();
    }

    /**
     * Returns the next treasure of the own player, sent only to this player with
     * {@code NEXT_TREASURE} (A-05). After the last treasure its identifier is {@code null}
     * and the player has to return to the start corner.
     *
     * @return read-only property, {@code null} until the first treasure arrived
     */
    public ReadOnlyObjectProperty<NextTreasureMessage.Data> nextTreasureProperty() {
        return nextTreasure.getReadOnlyProperty();
    }

    /**
     * Returns the result of the game sent with {@code GAME_OVER} (F-310).
     *
     * @return read-only property, {@code null} while the game runs
     */
    public ReadOnlyObjectProperty<GameOverMessage.Data> gameOverProperty() {
        return gameOver.getReadOnlyProperty();
    }

    /**
     * Returns how far the clock of the server is ahead of the own clock (A-39). Add it to the
     * own time to get the time of the server.
     *
     * @return server time minus own time at {@code SERVER_INFO}; zero before it arrived or if
     *     its time could not be read
     */
    public Duration serverClockOffset() {
        return serverClockOffset;
    }

    /**
     * Returns the id of the own player.
     *
     * @return the player id from {@code CONNECT_ACK}, or {@code null} before the login
     */
    public String ownPlayerId() {
        ConnectAckMessage.Data data = login.get();
        return data == null ? null : data.playerId();
    }

    /**
     * Registers a listener for every message from the server, called after the client has
     * handled it. Meant for the game view, which needs the messages of the running game.
     *
     * @param listener called on the UI thread
     */
    public void addMessageListener(Consumer<Message> listener) {
        messageListeners.add(Objects.requireNonNull(listener, "Listener"));
    }

    /**
     * Removes a listener added with {@link #addMessageListener(Consumer)}.
     *
     * @param listener the listener to remove
     */
    public void removeMessageListener(Consumer<Message> listener) {
        messageListeners.remove(listener);
    }

    /**
     * Connects to a game server and logs in with the user name (F-303). An existing connection
     * is closed first.
     *
     * <p>The state changes to {@link State#CONNECTING} at once. The outcome shows in
     * {@link #stateProperty()}: {@link State#IN_LOBBY} after a successful login, otherwise
     * {@link State#DISCONNECTED} with a message in {@link #errorMessageProperty()}.
     *
     * @param server the server to connect to
     * @param username user name of 1 to 50 characters, without surrounding blanks
     * @throws IllegalArgumentException if the user name is not valid for {@code CONNECT}
     */
    public void connect(ServerEntry server, String username) {
        Objects.requireNonNull(server, "Server");
        ConnectMessage connect = new ConnectMessage(new ConnectMessage.Data(username, null));
        closeQuietly();
        resetGameState();
        errorMessage.set("");
        state.set(State.CONNECTING);

        Attempt attempt = new Attempt(connect);
        current = attempt;
        connector.connect(server, attempt).whenComplete((connection, failure) -> {
            if (failure != null) {
                uiThread.execute(() -> attempt.failed(failure));
            }
        });
    }

    /**
     * Asks the server to start the game with the given configuration ({@code START_GAME},
     * F-304). Only possible in the lobby; the answer is {@code GAME_STARTED} or an error.
     *
     * @param settings configuration chosen by the admin
     * @return {@code true} if the request was sent, {@code false} outside the lobby
     */
    public boolean startGame(StartGameMessage.Data settings) {
        Objects.requireNonNull(settings, "Settings");
        if (state.get() != State.IN_LOBBY || current == null || current.connection == null) {
            return false;
        }
        errorMessage.set("");
        current.connection.send(new StartGameMessage(settings));
        return true;
    }

    /**
     * Inserts the spare tile ({@code PUSH_TILE}, F-306). Only possible during a running game;
     * whether the push is allowed decides the server, which answers with a new game state or an
     * error.
     *
     * @param push insertion position, direction and orientation of the spare tile
     * @return {@code true} if the command was sent, {@code false} outside a running game
     */
    public boolean pushTile(Push push) {
        Objects.requireNonNull(push, "Push");
        return sendInGame(new PushTileMessage(push));
    }

    /**
     * Moves the own figure to a field ({@code MOVE_FIGURE}, F-306). Moving to the own field is
     * allowed and ends the move as well (A-10).
     *
     * @param target the field to move to
     * @return {@code true} if the command was sent, {@code false} outside a running game
     */
    public boolean moveFigure(Coordinates target) {
        Objects.requireNonNull(target, "Target");
        return sendInGame(new MoveFigureMessage(new MoveFigureMessage.Data(target)));
    }

    /**
     * Skips the bonus phase or ends the move without moving ({@code PASS_MOVE}, F-306).
     *
     * @return {@code true} if the command was sent, {@code false} outside a running game
     */
    public boolean passMove() {
        return sendInGame(new PassMoveMessage(new PassMoveMessage.Data()));
    }

    /**
     * Leaves the server: sends {@code DISCONNECT} if logged in and closes the connection.
     * Leaving on purpose clears the error message.
     */
    public void disconnect() {
        closeQuietly();
        resetGameState();
        errorMessage.set("");
        state.set(State.DISCONNECTED);
    }

    /**
     * Clears the error message, for example once the player has read it.
     */
    public void clearError() {
        errorMessage.set("");
    }

    private void closeQuietly() {
        Attempt attempt = current;
        current = null;
        if (attempt == null || attempt.connection == null) {
            return;
        }
        State before = state.get();
        if (before == State.IN_LOBBY || before == State.IN_GAME) {
            attempt.connection.send(new DisconnectMessage(new DisconnectMessage.Data()));
        }
        attempt.connection.close();
    }

    private boolean sendInGame(Message command) {
        if (state.get() != State.IN_GAME || gameOver.get() != null || current == null
                || current.connection == null) {
            return false;
        }
        errorMessage.set("");
        current.connection.send(command);
        return true;
    }

    private void resetGameState() {
        login.set(null);
        lobbyPlayers.clear();
        canStart.set(false);
        clearGame();
        gameStart.set(null);
    }

    private void clearGame() {
        gameState.set(null);
        nextTreasure.set(null);
        gameOver.set(null);
    }

    private void handle(Attempt attempt, Message message) {
        if (message instanceof ServerInfoMessage info) {
            if (state.get() == State.CONNECTING) {
                LOG.log(System.Logger.Level.INFO, "Server {0}: {1}", info.data().serverVersion(),
                        info.data().motd());
                serverClockOffset = offsetTo(info.data().serverTime());
                attempt.connection.send(attempt.connect);
                state.set(State.LOGGING_IN);
            }
        } else if (message instanceof ConnectAckMessage ack) {
            if (state.get() == State.LOGGING_IN) {
                login.set(ack.data());
                state.set(State.IN_LOBBY);
            }
        } else if (message instanceof LobbyStateMessage lobby) {
            if (isLoggedIn()) {
                lobbyPlayers.setAll(lobby.data().players());
                canStart.set(lobby.data().canStart());
            }
        } else if (message instanceof PlayerUpdatedMessage update) {
            applyUpdate(update.data());
        } else if (message instanceof PlayerDisconnectedMessage left) {
            if (state.get() == State.IN_LOBBY) {
                lobbyPlayers.removeIf(player -> player.playerId().equals(left.data().playerId()));
            }
        } else if (message instanceof GameStartedMessage started) {
            if (isLoggedIn()) {
                clearGame();
                gameStart.set(started.data());
                state.set(State.IN_GAME);
            }
        } else if (message instanceof GameStateUpdateMessage update) {
            if (state.get() == State.IN_GAME) {
                gameState.set(update.data());
            }
        } else if (message instanceof NextTreasureMessage treasure) {
            if (state.get() == State.IN_GAME) {
                nextTreasure.set(treasure.data());
            }
        } else if (message instanceof GameOverMessage over) {
            if (state.get() == State.IN_GAME) {
                gameOver.set(over.data());
            }
        } else if (message instanceof ErrorMessage error) {
            handleError(error.data());
        }
        for (Consumer<Message> listener : messageListeners) {
            listener.accept(message);
        }
    }

    private void handleError(ErrorMessage.Data error) {
        LOG.log(System.Logger.Level.WARNING, "Server rejected {0}: {1} ({2})",
                error.correlationType(), error.errorCode(), error.message());
        String text = ErrorTexts.forCode(error.errorCode());
        if (state.get() == State.CONNECTING || state.get() == State.LOGGING_IN) {
            // A rejected login ends the attempt; the player may try again with another name.
            closeQuietly();
            resetGameState();
            state.set(State.DISCONNECTED);
        }
        errorMessage.set(text);
    }

    private void applyUpdate(PlayerUpdatedMessage.Data update) {
        for (int i = 0; i < lobbyPlayers.size(); i++) {
            LobbyPlayer player = lobbyPlayers.get(i);
            if (player.playerId().equals(update.playerId())) {
                lobbyPlayers.set(i, new LobbyPlayer(player.playerId(), player.username(),
                        player.playerColor(), player.isAdmin(),
                        update.isAiControlled() == null
                                ? player.isAiControlled() : update.isAiControlled(),
                        update.isConnected() == null
                                ? player.isConnected() : update.isConnected()));
                return;
            }
        }
    }

    private Duration offsetTo(String serverTime) {
        try {
            return Duration.between(clock.instant(), Instant.parse(serverTime));
        } catch (DateTimeParseException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot read the server time {0}", serverTime);
            return Duration.ZERO;
        }
    }

    private boolean isLoggedIn() {
        return state.get() == State.IN_LOBBY || state.get() == State.IN_GAME;
    }

    private void lost(String text) {
        current = null;
        resetGameState();
        state.set(State.DISCONNECTED);
        errorMessage.set(text);
    }

    /** Receives the events of one connection attempt and hands them to the UI thread. */
    private final class Attempt implements ServerConnection.Listener {

        private final ConnectMessage connect;
        /** Set on the UI thread once the connection is open. */
        private ServerConnection connection;

        Attempt(ConnectMessage connect) {
            this.connect = connect;
        }

        @Override
        public void onOpen(ServerConnection openConnection) {
            uiThread.execute(() -> {
                if (current == this) {
                    connection = openConnection;
                } else {
                    openConnection.close();
                }
            });
        }

        @Override
        public void onMessage(Message message) {
            uiThread.execute(() -> {
                if (current == this && connection != null) {
                    handle(this, message);
                }
            });
        }

        @Override
        public void onClose(int statusCode, String reason) {
            uiThread.execute(() -> {
                if (current == this) {
                    lost(ErrorTexts.CONNECTION_LOST);
                }
            });
        }

        @Override
        public void onError(Throwable error) {
            uiThread.execute(() -> {
                if (current == this) {
                    lost(ErrorTexts.CONNECTION_LOST);
                }
            });
        }

        void failed(Throwable failure) {
            if (current == this) {
                LOG.log(System.Logger.Level.WARNING, "Connection failed: {0}",
                        String.valueOf(ErrorTexts.unwrap(failure)));
                lost(ErrorTexts.forConnectionFailure(failure));
            }
        }
    }
}
