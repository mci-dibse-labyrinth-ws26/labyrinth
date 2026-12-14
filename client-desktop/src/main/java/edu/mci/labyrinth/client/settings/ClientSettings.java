package edu.mci.labyrinth.client.settings;

import java.util.Objects;

/**
 * Values the client keeps between two starts (Pflichtenheft 12.4).
 *
 * @param directoryUrl address of the directory the server list was last loaded from, empty if
 *     none was saved
 * @param username user name of the last login, empty if none was saved
 */
public record ClientSettings(String directoryUrl, String username) {

    /** Settings of a client that has not saved anything yet. */
    public static final ClientSettings EMPTY = new ClientSettings("", "");

    /**
     * Validates the settings and removes surrounding blanks.
     *
     * @throws NullPointerException if a value is {@code null}
     */
    public ClientSettings {
        directoryUrl = Objects.requireNonNull(directoryUrl, "Directory URL").strip();
        username = Objects.requireNonNull(username, "User name").strip();
    }
}
