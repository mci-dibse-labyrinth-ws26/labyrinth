package edu.mci.labyrinth.server;

import edu.mci.labyrinth.server.net.LabyrinthServer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.geometry.Pos;
import javafx.scene.control.Button;

/**
 * Main window of the game server (M-01).
 */
public final class ServerWindow extends Application {

    private LabyrinthServer server;

    /**
     * Creates the server window. Called by the JavaFX launcher.
     */
    public ServerWindow() {
    }

    @Override
    public void init() {
        server = LabyrinthServer.start(
            LabyrinthServer.DEFAULT_PORT,
            ServerVersion.current());

        System.out.println(ServerApp.banner()
            + " auf Port " + server.port());
    }

    @Override
    public void start(Stage stage) {
        Label banner = new Label(ServerApp.banner());
        Label status = new Label("Warte auf Spieler");

        Button startButton = new Button("Spiel starten");

        startButton.setOnAction(event -> {
            if (server.startGame()) {
                status.setText("Spiel gestartet");
                startButton.setDisable(true);
            } else {
                status.setText("Spielstart nicht möglich");
            }
        });

        VBox layout = new VBox(15, banner, status, startButton);
        layout.setAlignment(Pos.CENTER);

        stage.setTitle("Labyrinth-Server");
        stage.setScene(new Scene(layout, 640, 400));
        stage.show();
    }

    @Override
    public void stop() {
        if (server != null) {
            server.stop();
        }
    }
}
