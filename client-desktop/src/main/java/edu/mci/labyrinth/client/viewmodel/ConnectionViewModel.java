package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * View model of the connection screen: server list from the directory (F-301) and direct
 * connection by host and port (F-302).
 */
public final class ConnectionViewModel {

    /** Host suggested for a direct connection. */
    public static final String DEFAULT_HOST = "localhost";

    /** Port suggested for a direct connection (Pflichtenheft 3.3). */
    public static final int DEFAULT_PORT = 9000;

    private final Navigator navigator;
    private final ClientSession session;
    private final Supplier<List<ServerEntry>> serverSource;

    private final ObservableList<ServerEntry> servers = FXCollections.observableArrayList();
    private final ObjectProperty<ServerEntry> selectedServer = new SimpleObjectProperty<>();
    private final StringProperty host = new SimpleStringProperty(DEFAULT_HOST);
    private final StringProperty port = new SimpleStringProperty(String.valueOf(DEFAULT_PORT));
    private final ReadOnlyBooleanWrapper canConnectToSelected = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canConnectDirectly = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper statusMessage = new ReadOnlyStringWrapper("");

    /**
     * Creates the view model and loads the server list once.
     *
     * @param navigator navigation between the screens
     * @param session shared state that receives the chosen server
     * @param serverSource delivers the current server list; for now test data
     */
    public ConnectionViewModel(Navigator navigator, ClientSession session,
            Supplier<List<ServerEntry>> serverSource) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.serverSource = Objects.requireNonNull(serverSource, "Server source");

        canConnectToSelected.bind(selectedServer.isNotNull());
        canConnectDirectly.bind(Bindings.createBooleanBinding(
                () -> directServer().isPresent(), host, port));
        refresh();
    }

    /**
     * Returns the servers of the last refresh.
     *
     * @return observable list of servers
     */
    public ObservableList<ServerEntry> servers() {
        return servers;
    }

    /**
     * Returns the server selected in the list.
     *
     * @return property of the selected server, {@code null} if none is selected
     */
    public ObjectProperty<ServerEntry> selectedServerProperty() {
        return selectedServer;
    }

    /**
     * Returns the host entered for a direct connection.
     *
     * @return property of the host text
     */
    public StringProperty hostProperty() {
        return host;
    }

    /**
     * Returns the port entered for a direct connection.
     *
     * @return property of the port text
     */
    public StringProperty portProperty() {
        return port;
    }

    /**
     * Returns whether a server from the list is selected.
     *
     * @return read-only property, {@code true} if {@link #connectToSelected()} is possible
     */
    public ReadOnlyBooleanProperty canConnectToSelectedProperty() {
        return canConnectToSelected.getReadOnlyProperty();
    }

    /**
     * Returns whether host and port form a valid address.
     *
     * @return read-only property, {@code true} if {@link #connectDirectly()} is possible
     */
    public ReadOnlyBooleanProperty canConnectDirectlyProperty() {
        return canConnectDirectly.getReadOnlyProperty();
    }

    /**
     * Returns a short message about the server list.
     *
     * @return read-only property of the German status text
     */
    public ReadOnlyStringProperty statusMessageProperty() {
        return statusMessage.getReadOnlyProperty();
    }

    /**
     * Loads the server list again and clears the selection (F-301).
     */
    public void refresh() {
        servers.setAll(serverSource.get());
        selectedServer.set(null);
        statusMessage.set(servers.isEmpty()
                ? "Keine Server gefunden. Direkt verbinden ist weiterhin möglich."
                : servers.size() + " Server gefunden.");
    }

    /**
     * Remembers the selected server and opens the login. Without a selection nothing happens.
     */
    public void connectToSelected() {
        ServerEntry server = selectedServer.get();
        if (server != null) {
            open(server);
        }
    }

    /**
     * Remembers the entered address and opens the login (F-302). With an invalid address
     * nothing happens.
     */
    public void connectDirectly() {
        directServer().ifPresent(this::open);
    }

    private void open(ServerEntry server) {
        session.serverProperty().set(server);
        navigator.goTo(Screen.LOGIN);
    }

    private Optional<ServerEntry> directServer() {
        String hostText = host.get() == null ? "" : host.get().strip();
        if (hostText.isEmpty() || hostText.chars().anyMatch(Character::isWhitespace)) {
            return Optional.empty();
        }
        return parsePort(port.get()).map(number -> ServerEntry.direct(hostText, number));
    }

    /**
     * Parses a port number entered by the player.
     *
     * @param text the entered text, may be {@code null}
     * @return the port, or empty if the text is no number between 1 and 65535
     */
    public static Optional<Integer> parsePort(String text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            int number = Integer.parseInt(text.strip());
            if (number >= ServerEntry.MIN_PORT && number <= ServerEntry.MAX_PORT) {
                return Optional.of(number);
            }
            return Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
