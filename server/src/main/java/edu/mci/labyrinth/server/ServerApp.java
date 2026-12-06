package edu.mci.labyrinth.server;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.protocol.ProtocolVersion;
import edu.mci.labyrinth.server.net.LabyrinthServer;
import java.util.Arrays;
import javafx.application.Application;

/**
 * Entry point of the game server.
 *
 * <p>Starts the WebSocket endpoint on port {@value LabyrinthServer#DEFAULT_PORT} and opens the
 * server window. With the command line option {@code --headless} the server runs without a
 * window (S-04, F-237) until the process is stopped.
 */
public final class ServerApp {

    static final String HEADLESS_OPTION = "--headless";

    private ServerApp() {
    }

    /**
     * Starts the game server.
     *
     * @param args command line arguments; {@code --headless} starts the
     *             server without a window
     */
    public static void main(String[] args) {
        LabyrinthServer server =
                LabyrinthServer.start(LabyrinthServer.DEFAULT_PORT, ServerVersion.current());
        System.out.println(banner() + " auf Port " + server.port());

        if (isHeadless(args)) {
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        } else {
            Application.launch(ServerWindow.class, args);
            server.stop();
        }
    }

    static boolean isHeadless(String[] args) {
        return Arrays.asList(args).contains(HEADLESS_OPTION);
    }

    static String banner() {
        return "Labyrinth-Server " + ServerVersion.current() + " (Protokoll "
                + ProtocolVersion.CURRENT + ", Spielbrett " + Board.DEFAULT_SIZE + "x"
                + Board.DEFAULT_SIZE + ")";
    }
}
