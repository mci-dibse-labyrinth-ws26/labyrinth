package edu.mci.labyrinth.server;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.protocol.ProtocolVersion;
import edu.mci.labyrinth.server.config.SettingsStore;
import java.util.Arrays;
import javafx.application.Application;

/**
 * Entry point of the game server.
 *
 * <p>By default the server window opens; the game master checks the settings there and starts
 * the server (F-201). With the command line option {@code --headless} the server starts right
 * away with the settings from {@code server.properties}, or the defaults, and runs without a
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
        System.out.println(banner());

        if (isHeadless(args)) {
            SettingsStore store = SettingsStore.inWorkingDirectory();
            GameServer server = GameServer.start(store.load(), store.loadDirectorySettings(),
                    ServerVersion.current());
            System.out.println("Server läuft auf Port " + server.port());
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        } else {
            Application.launch(ServerWindow.class, args);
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
