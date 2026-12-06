package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.server.lobby.LobbyMember;
import java.time.InstantSource;

/**
 * What the server knows about one connection: its rate limit, how often it was rejected,
 * whether it has logged in and its pending {@code CONNECT} deadline.
 *
 * <p>Messages arrive on the WebSocket threads, the deadline on the scheduler thread; the
 * {@link ConnectionHandler} therefore synchronizes on the session while it changes it.
 */
final class ClientSession {

    private final ClientConnection connection;
    private final MessageRateLimiter rateLimiter;
    private int rejections;
    private LobbyMember member;
    private TaskScheduler.ScheduledTask connectDeadline;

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

    void setConnectDeadline(TaskScheduler.ScheduledTask connectDeadline) {
        this.connectDeadline = connectDeadline;
    }

    /** Cancels the {@code CONNECT} deadline, once the client logged in or is gone. */
    void cancelConnectDeadline() {
        if (connectDeadline != null) {
            connectDeadline.cancel();
            connectDeadline = null;
        }
    }
}
