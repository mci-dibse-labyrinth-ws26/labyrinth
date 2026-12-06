package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.server.lobby.LobbyMember;
import java.time.InstantSource;

/**
 * What the server knows about one connection: its rate limit, how often it was rejected and
 * whether it has logged in.
 */
final class ClientSession {

    private final ClientConnection connection;
    private final MessageRateLimiter rateLimiter;
    private int rejections;
    private LobbyMember member;

    ClientSession(ClientConnection connection, InstantSource clock) {
        this.connection = connection;
        this.rateLimiter = new MessageRateLimiter(clock);
    }

    ClientConnection connection() {
        return connection;
    }

    MessageRateLimiter rateLimiter() {
        return rateLimiter;
    }

    /**
     * Counts a rejected message.
     *
     * @return the number of rejected messages so far
     */
    int countRejection() {
        return ++rejections;
    }

    LobbyMember member() {
        return member;
    }

    boolean isLoggedIn() {
        return member != null;
    }

    void logIn(LobbyMember member) {
        this.member = member;
    }

    void logOut() {
        this.member = null;
    }
}
