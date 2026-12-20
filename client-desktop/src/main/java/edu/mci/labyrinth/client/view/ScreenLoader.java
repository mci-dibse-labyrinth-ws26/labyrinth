package edu.mci.labyrinth.client.view;

import edu.mci.labyrinth.client.directory.ServerListResult;
import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.client.viewmodel.ConnectionViewModel;
import edu.mci.labyrinth.client.viewmodel.GameViewModel;
import edu.mci.labyrinth.client.viewmodel.LobbyViewModel;
import edu.mci.labyrinth.client.viewmodel.LoginViewModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.time.Clock;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/**
 * Creates the view of a screen: a new view model, its controller and the FXML layout.
 *
 * <p>Every visit of a screen gets a fresh view model, which reads the shared state from the
 * {@link ClientSession} and talks to the game server through the {@link GameServerClient}.
 * The view model of the screen shown before is released, so it no longer reacts to the
 * client. The server list comes from the directory (F-104).
 */
public final class ScreenLoader {

    private static final String STYLESHEET = "client.css";

    private final Navigator navigator;
    private final ClientSession session;
    private final Function<String, ServerListResult> serverSource;
    private final Executor background;
    private final GameServerClient client;

    /** Releases the view model of the screen shown last. */
    private Runnable releaseCurrent = () -> { };

    /**
     * Creates a loader for the views of one client window.
     *
     * @param navigator navigation passed to every view model
     * @param session shared state passed to every view model
     * @param serverSource asks the directory at an address for the server list of the
     *     connection screen
     * @param background runs slow requests such as the one to the directory
     * @param client connection to the game server, shared by all view models
     */
    public ScreenLoader(Navigator navigator, ClientSession session,
            Function<String, ServerListResult> serverSource, Executor background,
            GameServerClient client) {
        this.navigator = Objects.requireNonNull(navigator, "Navigator");
        this.session = Objects.requireNonNull(session, "Session");
        this.serverSource = Objects.requireNonNull(serverSource, "Server source");
        this.background = Objects.requireNonNull(background, "Background executor");
        this.client = Objects.requireNonNull(client, "Client");
    }

    /**
     * Loads the view of a screen and releases the view model of the screen shown before.
     *
     * @param screen the screen to show
     * @return root node of the view
     * @throws UncheckedIOException if the FXML file cannot be read
     */
    public Parent load(Screen screen) {
        releaseCurrent.run();
        releaseCurrent = () -> { };
        Object controller = switch (screen) {
            case CONNECTION -> {
                client.disconnect();
                yield new ConnectionController(new ConnectionViewModel(
                        navigator, session, serverSource, background, Platform::runLater));
            }
            case LOGIN -> {
                LoginViewModel viewModel = new LoginViewModel(navigator, session, client);
                releaseCurrent = viewModel::dispose;
                yield new LoginController(viewModel);
            }
            case LOBBY -> {
                LobbyViewModel viewModel = new LobbyViewModel(navigator, session, client);
                releaseCurrent = viewModel::dispose;
                yield new LobbyController(viewModel);
            }
            case GAME -> {
                GameViewModel viewModel =
                        new GameViewModel(navigator, session, client, Clock.systemUTC());
                GameController gameController = new GameController(viewModel);
                releaseCurrent = () -> {
                    gameController.stop();
                    viewModel.dispose();
                };
                yield gameController;
            }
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
