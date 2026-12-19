package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.client.net.GameServerClient.State;
import java.util.Objects;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;

/**
 * View model of the login screen: the player enters a user name and logs in to the chosen
 * server (F-303, UC-04).
 *
 * <p>Logging in opens the connection through the {@link GameServerClient}. The lobby opens as
 * soon as the server confirms the login; a rejection or a failed connection is shown as a
 * message (F-308) and the player may try again.
 */
public final class LoginViewModel {

    /** Smallest length of a user name (F-303). */
    public static final int MIN_USERNAME_LENGTH = 1;

    /** Largest length of a user name (F-303). */
    public static final int MAX_USERNAME_LENGTH = 50;

    /** Shown while the connection is opened and the login is waiting for the server. */
    public static final String CONNECTING_HINT = "Verbindung zum Server wird aufgebaut …";

    private final Navigator navigator;
    private final ClientSession session;
    private final GameServerClient client;

    private final StringProperty username = new SimpleStringProperty("");
    private final ReadOnlyBooleanWrapper usernameValid = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canLogin = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper hint = new ReadOnlyStringWrapper();
    private final ReadOnlyStringWrapper errorMessage = new ReadOnlyStringWrapper("");
    private final ReadOnlyStringWrapper serverDescription = new ReadOnlyStringWrapper();
    private final ChangeListener<State> stateListener = (obs, old, state) -> onStateChanged(state);

    /**
     * Creates the view model for the server stored in the session.
     *
     * @param navigator navigation between the screens
     * @param session shared state with the chosen server; receives the user name
     * @param client connection to the game server used for the login
     */
    public LoginViewModel(Navigator navigator, ClientSession session, GameServerClient client) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.client = Objects.requireNonNull(client, "Client");

        ServerEntry server = session.serverProperty().get();
        serverDescription.set(server == null
                ? "Kein Server gewählt"
                : server.name() + " (" + server.address() + ")");
        username.set(session.usernameProperty().get());

        client.clearError();
        usernameValid.bind(Bindings.createBooleanBinding(
                () -> isValidUsername(username.get()), username));
        busy.set(isBusy(client.stateProperty().get()));
        canLogin.bind(usernameValid.and(busy.not()).and(Bindings.createBooleanBinding(
                () -> session.serverProperty().get() != null, session.serverProperty())));
        hint.bind(Bindings.createStringBinding(
                () -> busy.get() ? CONNECTING_HINT : hintFor(username.get()), username, busy));
        errorMessage.bind(client.errorMessageProperty());
        client.stateProperty().addListener(stateListener);
    }

    /**
     * Returns the entered user name.
     *
     * @return property of the user name as typed
     */
    public StringProperty usernameProperty() {
        return username;
    }

    /**
     * Returns whether the entered user name has 1 to 50 characters after removing surrounding
     * blanks (F-303).
     *
     * @return read-only property, {@code true} for a valid name
     */
    public ReadOnlyBooleanProperty usernameValidProperty() {
        return usernameValid.getReadOnlyProperty();
    }

    /**
     * Returns whether a login is in progress, so the screen can lock its input.
     *
     * @return read-only property, {@code true} while connecting and waiting for the server
     */
    public ReadOnlyBooleanProperty busyProperty() {
        return busy.getReadOnlyProperty();
    }

    /**
     * Returns whether {@link #login()} can start now: a valid name, a chosen server and no
     * login in progress.
     *
     * @return read-only property
     */
    public ReadOnlyBooleanProperty canLoginProperty() {
        return canLogin.getReadOnlyProperty();
    }

    /**
     * Returns a hint about the entered name, or the progress of the login.
     *
     * @return read-only property, empty if there is nothing to say
     */
    public ReadOnlyStringProperty hintProperty() {
        return hint.getReadOnlyProperty();
    }

    /**
     * Returns why the last login failed, for example a name already taken (F-308).
     *
     * @return read-only property, empty without error
     */
    public ReadOnlyStringProperty errorMessageProperty() {
        return errorMessage.getReadOnlyProperty();
    }

    /**
     * Returns name and address of the chosen server.
     *
     * @return read-only property of the server description
     */
    public ReadOnlyStringProperty serverDescriptionProperty() {
        return serverDescription.getReadOnlyProperty();
    }

    /**
     * Stores the name without surrounding blanks in the session and logs in to the chosen
     * server. Does nothing unless {@link #canLoginProperty()} is {@code true}.
     */
    public void login() {
        if (!canLogin.get()) {
            return;
        }
        String name = username.get().strip();
        session.usernameProperty().set(name);
        client.connect(session.serverProperty().get(), name);
    }

    /**
     * Cancels a login in progress and returns to the server selection.
     */
    public void back() {
        if (busy.get()) {
            client.disconnect();
        }
        navigator.goBack();
    }

    /**
     * Stops listening to the client. Called when the screen is left.
     */
    public void dispose() {
        client.stateProperty().removeListener(stateListener);
        errorMessage.unbind();
    }

    /**
     * Checks a user name: after removing surrounding blanks it has 1 to 50 characters (F-303).
     *
     * @param name the entered name, may be {@code null}
     * @return {@code true} if the name may be sent
     */
    public static boolean isValidUsername(String name) {
        int length = length(name);
        return length >= MIN_USERNAME_LENGTH && length <= MAX_USERNAME_LENGTH;
    }

    private void onStateChanged(State state) {
        busy.set(isBusy(state));
        if (state == State.IN_LOBBY) {
            navigator.goTo(Screen.LOBBY);
        }
    }

    private static boolean isBusy(State state) {
        return state == State.CONNECTING || state == State.LOGGING_IN;
    }

    private static String hintFor(String name) {
        int length = length(name);
        if (length < MIN_USERNAME_LENGTH) {
            return "Bitte einen Benutzernamen eingeben.";
        }
        if (length > MAX_USERNAME_LENGTH) {
            return "Höchstens " + MAX_USERNAME_LENGTH + " Zeichen, derzeit " + length + ".";
        }
        return "";
    }

    private static int length(String name) {
        if (name == null) {
            return 0;
        }
        String stripped = name.strip();
        return stripped.codePointCount(0, stripped.length());
    }
}
