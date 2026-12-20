package edu.mci.labyrinth.client;

import edu.mci.labyrinth.client.directory.DirectoryServerList;
import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.client.net.WebSocketConnector;
import edu.mci.labyrinth.client.settings.ClientSettings;
import edu.mci.labyrinth.client.settings.ClientSettingsStore;
import edu.mci.labyrinth.client.view.ScreenLoader;
import java.io.UncheckedIOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Entry point of the desktop client (M-03).
 *
 * <p>Opens one window at the minimum resolution of 1280 x 720 pixels (Pflichtenheft 3.3) and
 * swaps its content whenever the {@link Navigator} changes the screen.
 *
 * <p>The server list comes from the shared directory. Its address can be set on the command
 * line with {@code --directory=http://host:port} and changed on the connection screen (F-105);
 * without it the address of the last start or {@value DirectoryServerList#DEFAULT_URL} is
 * used. Directory address and last user name are kept in {@code client.properties}
 * (Pflichtenheft 12.4).
 *
 * <p>The game server is reached over WebSocket; all its events are handled on the JavaFX
 * thread. Closing the window leaves the server with {@code DISCONNECT}.
 */
public class ClientApp extends Application {

    /** Width of the window at start. */
    static final double WIDTH = 1280;

    /** Height of the window at start. */
    static final double HEIGHT = 720;

    /** Name of the command line option for the directory address, used as --directory=URL. */
    static final String DIRECTORY_OPTION = "directory";

    /** How long the directory may take to accept the connection. */
    static final Duration DIRECTORY_CONNECT_TIMEOUT = Duration.ofSeconds(3);

    private static final System.Logger LOG = System.getLogger(ClientApp.class.getName());

    private GameServerClient client;
    private ExecutorService background;

    /**
     * Creates the client application. Called by the JavaFX launcher.
     */
    public ClientApp() {
    }

    /**
     * Starts the desktop client.
     *
     * @param args command line arguments, passed on to JavaFX; {@code --directory=URL} sets
     *             the address of the directory
     */
    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        Navigator navigator = new Navigator(Screen.CONNECTION);
        ClientSession session = new ClientSession();
        ClientSettingsStore store = ClientSettingsStore.inWorkingDirectory();
        ClientSettings saved = load(store);
        session.directoryUrlProperty().set(
                directoryUrl(getParameters().getNamed(), saved.directoryUrl()));
        session.usernameProperty().set(saved.username());
        session.directoryUrlProperty().addListener(obs -> save(store, session));
        session.usernameProperty().addListener(obs -> save(store, session));
        save(store, session);
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(DIRECTORY_CONNECT_TIMEOUT)
                .build();
        background = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "directory");
            thread.setDaemon(true);
            return thread;
        });
        client = new GameServerClient(new WebSocketConnector(), Platform::runLater);
        // The connection screen asks the directory at the address shown on the screen.
        ScreenLoader loader = new ScreenLoader(navigator, session,
                url -> new DirectoryServerList(url, http).fetch(), background, client);

        Scene scene = new Scene(loader.load(navigator.currentScreen()), WIDTH, HEIGHT);
        scene.getStylesheets().add(ScreenLoader.stylesheet());
        navigator.currentScreenProperty().addListener((obs, old, screen) -> {
            scene.setRoot(loader.load(screen));
            stage.setTitle(windowTitle(screen));
        });

        stage.setTitle(windowTitle(navigator.currentScreen()));
        stage.setMinWidth(1024);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (client != null) {
            client.disconnect();
        }
        if (background != null) {
            background.shutdownNow();
        }
    }

    /**
     * Reads the directory address from the named command line options.
     *
     * @param namedOptions options given as {@code --name=value}
     * @return the value of {@code --directory}, or the default address if it is missing or blank
     */
    static String directoryUrl(Map<String, String> namedOptions) {
        return directoryUrl(namedOptions, "");
    }

    /**
     * Chooses the directory address: the command line first, then the saved address, then the
     * default (F-105, Pflichtenheft 12.4).
     *
     * @param namedOptions options given as {@code --name=value}
     * @param savedUrl address saved at the last start, may be empty
     * @return the address to start with
     */
    static String directoryUrl(Map<String, String> namedOptions, String savedUrl) {
        String url = namedOptions.get(DIRECTORY_OPTION);
        if (url != null && !url.isBlank()) {
            return url.strip();
        }
        if (savedUrl != null && !savedUrl.isBlank()) {
            return savedUrl.strip();
        }
        return DirectoryServerList.DEFAULT_URL;
    }

    private static ClientSettings load(ClientSettingsStore store) {
        try {
            return store.load();
        } catch (UncheckedIOException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot read {0}: {1}", store.file(),
                    e.getMessage());
            return ClientSettings.EMPTY;
        }
    }

    private static void save(ClientSettingsStore store, ClientSession session) {
        try {
            store.save(new ClientSettings(session.directoryUrlProperty().get(),
                    session.usernameProperty().get()));
        } catch (UncheckedIOException e) {
            // The client works without the file; only the values of the next start are lost.
            LOG.log(System.Logger.Level.WARNING, "Cannot save {0}: {1}", store.file(),
                    e.getMessage());
        }
    }

    static String windowTitle(Screen screen) {
        return "Das verrückte Labyrinth – " + screen.title();
    }
}
