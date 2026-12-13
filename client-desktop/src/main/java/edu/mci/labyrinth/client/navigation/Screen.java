package edu.mci.labyrinth.client.navigation;

/**
 * Screens of the desktop client in the order a player passes through them (M-03).
 */
public enum Screen {

    /** Server list from the directory and direct connection by host and port (F-301, F-302). */
    CONNECTION("Server wählen"),

    /** Entry of the user name for the chosen server (F-303). */
    LOGIN("Anmeldung"),

    /** Players waiting for the game and, for the admin, the game configuration (F-304). */
    LOBBY("Lobby"),

    /** Board, players, target and events of the running game (F-305). */
    GAME("Spiel");

    private final String title;

    Screen(String title) {
        this.title = title;
    }

    /**
     * Returns the title shown in the window bar.
     *
     * @return the German title of the screen
     */
    public String title() {
        return title;
    }
}
