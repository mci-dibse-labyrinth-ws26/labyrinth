package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.testdata.SampleData;
import edu.mci.labyrinth.client.viewmodel.ConnectionViewModel;
import edu.mci.labyrinth.client.viewmodel.GameViewModel;
import edu.mci.labyrinth.client.viewmodel.LobbyViewModel;
import edu.mci.labyrinth.client.viewmodel.LoginViewModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/**
 * Creates the view of a screen: a new view model, its controller and the FXML layout.
 *
 * <p>Every visit of a screen gets a fresh view model, which reads the shared state from the
 * {@link ClientSession}. The server list comes from the directory (F-104); the other data
 * sources are test data until the network tickets follow.
 */
public final class ScreenLoader {

    private static final String STYLESHEET = "client.css";

    private final Navigator navigator;
    private final ClientSession session;
    private final Supplier<List<ServerEntry>> serverSource;

    /**
     * Creates a loader whose connection screen shows the sample servers. Used by tests.
     *
     * @param navigator navigation passed to every view model
     * @param session shared state passed to every view model
     */
    public ScreenLoader(Navigator navigator, ClientSession session) {
        this(navigator, session, SampleData::servers);
    }

    /**
     * Creates a loader for the views of one client window.
     *
     * @param navigator navigation passed to every view model
     * @param session shared state passed to every view model
     * @param serverSource delivers the server list of the connection screen, for example
     *     {@code DirectoryServerList::fetchServers}
     */
    public ScreenLoader(Navigator navigator, ClientSession session,
            Supplier<List<ServerEntry>> serverSource) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.serverSource = Objects.requireNonNull(serverSource, "Server source");
    }

    /**
     * Loads the view of a screen.
     *
     * @param screen the screen to show
     * @return root node of the view
     * @throws UncheckedIOException if the FXML file cannot be read
     */
    public Parent load(Screen screen) {
        Object controller = switch (screen) {
            case CONNECTION -> new ConnectionController(
                    new ConnectionViewModel(navigator, session, serverSource));
            case LOGIN -> new LoginController(new LoginViewModel(navigator, session));
            case LOBBY -> new LobbyController(new LobbyViewModel(
                    navigator, session, SampleData::lobbyPlayers, SampleData::gameSetup));
            case GAME -> new GameController(new GameViewModel(navigator, session));
        };
        FXMLLoader loader = new FXMLLoader(resource(fxmlFile(screen)));
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load view " + fxmlFile(screen), e);
        }
    }

    /**
     * Returns the address of the stylesheet shared by all views.
     *
     * @return external form of the stylesheet URL
     */
    public static String stylesheet() {
        return resource(STYLESHEET).toExternalForm();
    }

    static String fxmlFile(Screen screen) {
        return screen.name().toLowerCase(Locale.ROOT) + ".fxml";
    }

    static URL resource(String name) {
        URL url = ScreenLoader.class.getResource(name);
        if (url == null) {
            throw new IllegalStateException("Missing resource " + name);
        }
        return url;
    }
}
