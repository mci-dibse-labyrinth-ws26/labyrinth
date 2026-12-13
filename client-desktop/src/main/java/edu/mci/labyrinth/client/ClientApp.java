package edu.mci.labyrinth.client;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.view.ScreenLoader;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Entry point of the desktop client (M-03).
 *
 * <p>Opens one window at the minimum resolution of 1280 x 720 pixels (Pflichtenheft 3.3) and
 * swaps its content whenever the {@link Navigator} changes the screen.
 */
public class ClientApp extends Application {

    /** Width of the window at start. */
    static final double WIDTH = 1280;

    /** Height of the window at start. */
    static final double HEIGHT = 720;

    /**
     * Creates the client application. Called by the JavaFX launcher.
     */
    public ClientApp() {
    }

    /**
     * Starts the desktop client.
     *
     * @param args command line arguments, passed on to JavaFX
     */
    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        Navigator navigator = new Navigator(Screen.CONNECTION);
        ClientSession session = new ClientSession();
        ScreenLoader loader = new ScreenLoader(navigator, session);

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

    static String windowTitle(Screen screen) {
        return "Das verrückte Labyrinth – " + screen.title();
    }
}
