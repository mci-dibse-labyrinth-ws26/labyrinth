package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.server.lobby.LoginRejectedException.Reason;
import java.util.Collection;
import java.util.Objects;

/**
 * Checks whether a player may join the lobby (V-16) and whether the username is valid (A-26).
 *
 * <p>The checks run in this order: no game running, valid username, free seat, free name.
 * Reconnecting with an identifier token during a game is not handled here.
 */
public final class LoginValidator {

    /** Longest allowed username in characters (Unicode code points, A-26). */
    public static final int MAX_USERNAME_LENGTH = 50;

    private LoginValidator() {
    }

    /**
     * Checks a login against the current lobby.
     *
     * @param username the requested username
     * @param takenNames usernames of the players already in the lobby
     * @param maxPlayers number of seats in the lobby
     * @param gameRunning whether a game is currently running
     * @throws LoginRejectedException if the player may not join
     */
    public static void validateLogin(String username, Collection<String> takenNames,
            int maxPlayers, boolean gameRunning) throws LoginRejectedException {
        Objects.requireNonNull(takenNames, "Taken names must not be null");

        if (gameRunning) {
            throw new LoginRejectedException(Reason.GAME_ALREADY_STARTED,
                    "A game is already running");
        }

        validateUsername(username);

        if (takenNames.size() >= maxPlayers) {
            throw new LoginRejectedException(Reason.LOBBY_FULL,
                    "The lobby is full (" + maxPlayers + " players)");
        }

        for (String taken : takenNames) {
            if (taken.equalsIgnoreCase(username)) {
                throw new LoginRejectedException(Reason.USERNAME_TAKEN,
                        "The username '" + username + "' is already taken");
            }
        }
    }

    /**
     * Checks the rules for usernames (A-26): 1 to 50 characters, no control characters and no
     * whitespace at the start or end.
     *
     * @param username the requested username
     * @throws LoginRejectedException with reason {@link Reason#INVALID_USERNAME} if a rule is
     *     broken
     */
    public static void validateUsername(String username) throws LoginRejectedException {
        if (username == null || username.isEmpty()) {
            throw invalid("The username must not be empty");
        }

        int length = username.codePointCount(0, username.length());
        if (length > MAX_USERNAME_LENGTH) {
            throw invalid("The username must have at most " + MAX_USERNAME_LENGTH
                    + " characters, has " + length);
        }

        if (username.codePoints().anyMatch(Character::isISOControl)) {
            throw invalid("The username must not contain control characters");
        }

        int first = username.codePointAt(0);
        int last = username.codePointBefore(username.length());
        if (Character.isWhitespace(first) || Character.isWhitespace(last)
                || Character.isSpaceChar(first) || Character.isSpaceChar(last)) {
            throw invalid("The username must not start or end with whitespace");
        }
    }

    private static LoginRejectedException invalid(String message) {
        return new LoginRejectedException(Reason.INVALID_USERNAME, message);
    }
}
