package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import java.util.Objects;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * View model of the login screen: the player enters a user name for the chosen server (F-303).
 */
public final class LoginViewModel {

    /** Smallest length of a user name (F-303). */
    public static final int MIN_USERNAME_LENGTH = 1;

    /** Largest length of a user name (F-303). */
    public static final int MAX_USERNAME_LENGTH = 50;

    private final Navigator navigator;
    private final ClientSession session;

    private final StringProperty username = new SimpleStringProperty("");
    private final ReadOnlyBooleanWrapper usernameValid = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper hint = new ReadOnlyStringWrapper();
    private final ReadOnlyStringWrapper serverDescription = new ReadOnlyStringWrapper();

    /**
     * Creates the view model for the server stored in the session.
     *
     * @param navigator navigation between the screens
     * @param session shared state with the chosen server; receives the user name
     */
    public LoginViewModel(Navigator navigator, ClientSession session) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");

        ServerEntry server = session.serverProperty().get();
        serverDescription.set(server == null
                ? "Kein Server gewählt"
                : server.name() + " (" + server.address() + ")");
        username.set(session.usernameProperty().get());

        usernameValid.bind(Bindings.createBooleanBinding(
                () -> isValidUsername(username.get()), username));
        hint.bind(Bindings.createStringBinding(() -> hintFor(username.get()), username));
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
     * Returns whether the entered user name may be sent.
     *
     * @return read-only property, {@code true} if {@link #login()} is possible
     */
    public ReadOnlyBooleanProperty usernameValidProperty() {
        return usernameValid.getReadOnlyProperty();
    }

    /**
     * Returns a hint why the user name cannot be sent yet.
     *
     * @return read-only property of the German hint, empty for a valid name
     */
    public ReadOnlyStringProperty hintProperty() {
        return hint.getReadOnlyProperty();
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
     * Stores the user name without surrounding blanks and opens the lobby. With an invalid name
     * nothing happens.
     */
    public void login() {
        if (!usernameValid.get()) {
            return;
        }
        session.usernameProperty().set(username.get().strip());
        navigator.goTo(Screen.LOBBY);
    }

    /**
     * Returns to the server selection.
     */
    public void back() {
        navigator.goBack();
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
