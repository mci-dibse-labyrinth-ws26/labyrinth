package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.PlayerColor;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The players waiting for the next game, in the order they joined.
 *
 * <p>The lobby is the only place that knows which names and colors are taken. Colors are given
 * in the order {@code RED, BLUE, GREEN, YELLOW}; a player who joins gets the first free color,
 * so a color freed by a leaving player is given again (A-06). The player who joined first is
 * the admin; when the admin leaves, the next oldest player takes over (A-35).
 *
 * <p>All methods are synchronized, because the WebSocket server calls them from several threads.
 * Listeners registered with {@link #addChangeListener(Runnable)} learn about every change, for
 * example the server window that shows the lobby (F-205).
 */
public final class Lobby {

    private static final int TOKEN_BYTES = 32;

    private final int maxPlayers;
    private final List<LobbyMember> members = new ArrayList<>();
    private final SecureRandom random = new SecureRandom();
    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private boolean gameRunning;

    /**
     * Creates an empty lobby.
     *
     * @param maxPlayers number of seats, between 2 and 4
     * @throws IllegalArgumentException if the number of seats is outside 2 to 4
     */
    public Lobby(int maxPlayers) {
        if (maxPlayers < GameConfig.MIN_PLAYERS || maxPlayers > GameConfig.MAX_PLAYERS) {
            throw new IllegalArgumentException("maxPlayers must be between "
                    + GameConfig.MIN_PLAYERS + " and " + GameConfig.MAX_PLAYERS
                    + ", was " + maxPlayers);
        }
        this.maxPlayers = maxPlayers;
    }

    /**
     * Lets a player join after checking the login (V-16).
     *
     * @param username the requested username
     * @return the new member with player id, color and identifier token
     * @throws LoginRejectedException if the player may not join
     */
    public synchronized LobbyMember join(String username) throws LoginRejectedException {
        List<String> takenNames = members.stream().map(LobbyMember::username).toList();
        LoginValidator.validateLogin(username, takenNames, maxPlayers, gameRunning);

        LobbyMember member = new LobbyMember(
                UUID.randomUUID().toString(), username, firstFreeColor(), newToken());
        members.add(member);
        notifyChange();
        return member;
    }

    /**
     * Removes a player and frees the name and the color (A-40).
     *
     * @param playerId identifier of the leaving player
     * @return {@code true} if the player was in the lobby
     */
    public synchronized boolean leave(String playerId) {
        boolean removed = members.removeIf(member -> member.playerId().equals(playerId));
        if (removed) {
            notifyChange();
        }
        return removed;
    }

    /**
     * Returns the players in the order they joined.
     *
     * @return unmodifiable copy of the members
     */
    public synchronized List<LobbyMember> members() {
        return List.copyOf(members);
    }

    /**
     * Returns the admin, the player who has been in the lobby longest (A-35).
     *
     * @return the admin, or empty if the lobby is empty
     */
    public synchronized Optional<LobbyMember> admin() {
        return members.stream().findFirst();
    }

    /**
     * Checks whether a player is the admin (A-35).
     *
     * @param playerId identifier of the player
     * @return {@code true} if the player is the admin
     */
    public synchronized boolean isAdmin(String playerId) {
        return admin().map(member -> member.playerId().equals(playerId)).orElse(false);
    }

    /**
     * Returns the number of seats.
     *
     * @return the maximum number of players
     */
    public int maxPlayers() {
        return maxPlayers;
    }

    /**
     * Returns whether a game is running; while it runs, nobody can join.
     *
     * @return {@code true} if a game is running
     */
    public synchronized boolean isGameRunning() {
        return gameRunning;
    }

    /**
     * Marks whether a game is running.
     *
     * @param gameRunning {@code true} when a game starts, {@code false} when it ends
     */
    public synchronized void setGameRunning(boolean gameRunning) {
        if (this.gameRunning != gameRunning) {
            this.gameRunning = gameRunning;
            notifyChange();
        }
    }

    /**
     * Registers a listener that is called after every change of the members or of the game
     * state.
     *
     * <p>The listener runs on the thread that changed the lobby while the lobby is locked, so it
     * must return quickly and must not block; it should read the new state with
     * {@link #members()} or hand the work to its own thread.
     *
     * @param listener called after every change
     */
    public void addChangeListener(Runnable listener) {
        changeListeners.add(Objects.requireNonNull(listener, "Listener must not be null"));
    }

    /**
     * Removes a listener registered with {@link #addChangeListener(Runnable)}.
     *
     * @param listener the listener to remove
     */
    public void removeChangeListener(Runnable listener) {
        changeListeners.remove(listener);
    }

    private void notifyChange() {
        changeListeners.forEach(Runnable::run);
    }

    private PlayerColor firstFreeColor() {
        Set<PlayerColor> free = EnumSet.allOf(PlayerColor.class);
        members.forEach(member -> free.remove(member.color()));
        // There is always a free color: at most 4 players and 4 colors.
        return free.iterator().next();
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
