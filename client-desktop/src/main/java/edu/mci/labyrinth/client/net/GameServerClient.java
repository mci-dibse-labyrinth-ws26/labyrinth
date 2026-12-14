package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;
import edu.mci.labyrinth.protocol.message.event.ConnectAckMessage;
import edu.mci.labyrinth.protocol.message.event.ErrorMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.LobbyStateMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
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
 * The client's side of the conversation with one game server: login and lobby (F-303, F-304,
 * UC-04, Pflichtenheft 9.7).
 *
 * <p>After the connection is open the server sends {@code SERVER_INFO}; the client answers at
 * once with {@code CONNECT} and the user name. {@code CONNECT_ACK} completes the login, and
 * from then on every {@code LOBBY_STATE} replaces the list of players. Rejections arrive as
 * {@code ERROR} and are shown with {@link ErrorTexts} (F-308).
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

        /** The game has started ({@code GAME_STARTED}). */
        IN_GAME
    }

    private static final System.Logger LOG = System.getLogger(GameServerClient.class.getName());

    private final ServerConnector connector;
    private final Executor uiThread;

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
    private final List<Consumer<Message>> messageListeners = new CopyOnWriteArrayList<>();

    /** The connection attempt whose events count; {@code null} without connection. */
    private Attempt current;

    /**
     * Creates a client without connection.
     *
     * @param connector opens the connections, in the application a {@link WebSocketConnector}
     * @param uiThread runs the handling of network events, in the application
     *     {@code Platform::runLater}
     */
    public GameServerClient(ServerConnector connector, Executor uiThread) {
        this.connector = Objects.requireNonNull(connector, "Connector");
        this.uiThread = Objects.requireNonNull(uiThread, "UI thread");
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

    private void resetGameState() {
        login.set(null);
        lobbyPlayers.clear();
        canStart.set(false);
        gameStart.set(null);
    }

    private void handle(Attempt attempt, Message message) {
        if (message instanceof ServerInfoMessage info) {
            if (state.get() == State.CONNECTING) {
                LOG.log(System.Logger.Level.INFO, "Server {0}: {1}", info.data().serverVersion(),
                        info.data().motd());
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
                gameStart.set(started.data());
                state.set(State.IN_GAME);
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
