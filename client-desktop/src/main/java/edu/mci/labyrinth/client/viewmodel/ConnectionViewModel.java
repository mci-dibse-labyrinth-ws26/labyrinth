package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.directory.DirectoryServerList;
import edu.mci.labyrinth.client.directory.ServerListResult;
import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Function;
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
 * connection by host and port (F-302, UC-03).
 *
 * <p>The list is loaded in the background, so a slow or missing directory does not block the
 * window. The address of the directory can be changed on the screen (F-105); the address of
 * the last refresh is kept in the session.
 */
public final class ConnectionViewModel {

    /** Host suggested for a direct connection. */
    public static final String DEFAULT_HOST = "localhost";

    /** Port suggested for a direct connection (Pflichtenheft 3.3). */
    public static final int DEFAULT_PORT = 9000;

    /** Shown while the server list is loading. */
    public static final String LOADING_MESSAGE = "Serverliste wird geladen …";

    private final Navigator navigator;
    private final ClientSession session;
    private final Function<String, ServerListResult> serverSource;
    private final Executor background;
    private final Executor uiThread;

    private final ObservableList<ServerEntry> servers = FXCollections.observableArrayList();
    private final StringProperty directoryUrl = new SimpleStringProperty();
    private final ObjectProperty<ServerEntry> selectedServer = new SimpleObjectProperty<>();
    private final StringProperty host = new SimpleStringProperty(DEFAULT_HOST);
    private final StringProperty port = new SimpleStringProperty(String.valueOf(DEFAULT_PORT));
    private final ReadOnlyBooleanWrapper canConnectToSelected = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canConnectDirectly = new ReadOnlyBooleanWrapper();
    private final ReadOnlyStringWrapper statusMessage = new ReadOnlyStringWrapper("");
    private final ReadOnlyBooleanWrapper loading = new ReadOnlyBooleanWrapper();

    /** Number of the latest refresh; answers of older refreshes are dropped. */
    private int refreshCount;

    /**
     * Creates the view model and starts loading the server list.
     *
     * @param navigator navigation between the screens
     * @param session shared state with the directory address; receives the chosen server
     * @param serverSource asks the directory at the given address for the server list
     * @param background runs the request to the directory
     * @param uiThread applies the answer, in the application {@code Platform::runLater}
     */
    public ConnectionViewModel(Navigator navigator, ClientSession session,
            Function<String, ServerListResult> serverSource, Executor background,
            Executor uiThread) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.serverSource = Objects.requireNonNull(serverSource, "Server source");
        this.background = Objects.requireNonNull(background, "Background executor");
        this.uiThread = Objects.requireNonNull(uiThread, "UI thread");

        String savedUrl = session.directoryUrlProperty().get();
        directoryUrl.set(savedUrl == null || savedUrl.isBlank()
                ? DirectoryServerList.DEFAULT_URL : savedUrl);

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
     * Returns the address of the directory as entered on the screen (F-105).
     *
     * @return property of the address text
     */
    public StringProperty directoryUrlProperty() {
        return directoryUrl;
    }

    /**
     * Returns whether the server list is being loaded.
     *
     * @return read-only property, {@code true} until the directory answered
     */
    public ReadOnlyBooleanProperty loadingProperty() {
        return loading.getReadOnlyProperty();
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
     * Loads the server list from the entered directory address and clears the selection
     * (F-301). The list fills once the directory answered; an invalid address is reported
     * without a request.
     */
    public void refresh() {
        String url = directoryUrl.get() == null ? "" : directoryUrl.get().strip();
        selectedServer.set(null);
        if (!isValidDirectoryUrl(url)) {
            refreshCount++;
            loading.set(false);
            servers.clear();
            statusMessage.set("Bitte eine gültige Verzeichnisadresse angeben, z. B. "
                    + DirectoryServerList.DEFAULT_URL + ".");
            return;
        }
        session.directoryUrlProperty().set(url);
        int refresh = ++refreshCount;
        loading.set(true);
        statusMessage.set(LOADING_MESSAGE);
        background.execute(() -> {
            ServerListResult result;
            try {
                result = serverSource.apply(url);
            } catch (RuntimeException e) {
                result = ServerListResult.unreachable();
            }
            ServerListResult answer = result;
            uiThread.execute(() -> show(refresh, url, answer));
        });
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

    private void show(int refresh, String url, ServerListResult result) {
        if (refresh != refreshCount) {
            return;
        }
        loading.set(false);
        servers.setAll(result.servers());
        selectedServer.set(null);
        if (!result.reachable()) {
            statusMessage.set("Verzeichnis " + url + " nicht erreichbar. Direkt verbinden ist "
                    + "weiterhin möglich.");
        } else if (servers.isEmpty()) {
            statusMessage.set("Keine Server gefunden. Direkt verbinden ist weiterhin möglich.");
        } else {
            statusMessage.set(servers.size() + " Server gefunden.");
        }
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
     * Checks an address of the directory: an absolute {@code http} or {@code https} address
     * with a host.
     *
     * @param url the entered address, may be {@code null}
     * @return {@code true} if the address can be asked for the server list
     */
    public static boolean isValidDirectoryUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(url.strip());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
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
