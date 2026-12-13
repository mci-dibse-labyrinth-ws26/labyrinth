package edu.mci.labyrinth.server;

import edu.mci.labyrinth.server.config.ServerSettings;
import edu.mci.labyrinth.server.config.SettingsStore;
import edu.mci.labyrinth.server.lobby.Lobby;
import edu.mci.labyrinth.server.log.GameLog;
import edu.mci.labyrinth.server.log.GameLogEntry;
import edu.mci.labyrinth.server.ui.GameLogViewModel;
import edu.mci.labyrinth.server.ui.LobbyViewModel;
import edu.mci.labyrinth.server.ui.ServerController;
import edu.mci.labyrinth.server.ui.SettingsController;
import edu.mci.labyrinth.server.ui.SettingsViewModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import edu.mci.labyrinth.server.net.LabyrinthServer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.geometry.Pos;
import javafx.scene.control.Button;

/**
 * Main window of the game server (M-01).
 *
 * <p>The window first shows the settings form, filled from {@code server.properties}
 * (F-201, 12.4). Once the values are valid, it saves them, starts the server and switches to
 * the lobby and the game log (F-205, F-206, M-07). Closing the window stops the server.
 */
public final class ServerWindow extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(ServerWindow.class);

    private static final String UI = "/edu/mci/labyrinth/server/ui/";

    private final SettingsStore store = SettingsStore.inWorkingDirectory();
    private Stage stage;
    private GameServer server;
    private Consumer<GameLogEntry> logListener;
    private LabyrinthServer server;

    /**
     * Creates the server window. Called by the JavaFX launcher.
     */
    public ServerWindow() {
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.setTitle("Labyrinth-Server");

        SettingsViewModel settings = new SettingsViewModel(store.load());
        Parent root = load("SettingsView.fxml",
                new SettingsController(settings, this::startServer));
        stage.setScene(scene(root));
        stage.show();
    }

    @Override
    public void stop() {
        if (logListener != null) {
            GameLog.shared().removeListener(logListener);
        }
        if (server != null) {
            server.stop();
        }
    }

    private void startServer(ServerSettings settings) {
        try {
            store.save(settings);
        } catch (UncheckedIOException exception) {
            LOG.error("Settings could not be saved", exception);
        }

        try {
            server = GameServer.start(settings, ServerVersion.current());
        } catch (RuntimeException exception) {
            LOG.error("Server could not be started on port {}", settings.port(), exception);
            new Alert(Alert.AlertType.ERROR, "Der Server konnte auf Port " + settings.port()
                    + " nicht gestartet werden. Ist der Port schon belegt?").showAndWait();
            return;
        }

        GameLogViewModel gameLog = new GameLogViewModel(GameLog.DEFAULT_CAPACITY);
        gameLog.addAll(GameLog.shared().entries());
        logListener = entry -> Platform.runLater(() -> gameLog.add(entry));
        GameLog.shared().addListener(logListener);

        Lobby lobby = server.lobby();
        LobbyViewModel lobbyView = new LobbyViewModel(server::startGame);
        lobby.addChangeListener(() -> Platform.runLater(
                () -> lobbyView.update(lobby.members(), lobby.isGameRunning())));

        String summary = settings.serverName() + " · Port " + server.port() + " · Spielfeld "
                + settings.rows() + "x" + settings.cols() + " · bis zu " + settings.maxPlayers()
                + " Spieler";
        Parent root = load("ServerView.fxml", new ServerController(lobbyView, gameLog, summary));
        stage.setScene(scene(root));
    }

    private static Parent load(String fxml, Object controller) {
        FXMLLoader loader = new FXMLLoader(ServerWindow.class.getResource(UI + fxml));
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException exception) {
            throw new UncheckedIOException("View " + fxml + " cannot be loaded", exception);
        }
    }

    private static Scene scene(Parent root) {
        Scene scene = new Scene(root, 1000, 640);
        scene.getStylesheets().add(
                ServerWindow.class.getResource(UI + "server.css").toExternalForm());
        return scene;
    }
}
