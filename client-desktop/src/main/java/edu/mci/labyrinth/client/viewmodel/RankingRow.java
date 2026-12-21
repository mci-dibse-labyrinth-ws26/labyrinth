package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.core.PlayerColor;
import java.util.Objects;

/**
 * One line of the ranking shown after the game (F-310, Pflichtenheft 7.3): rank, player and the
 * key figures as the server sent them with {@code GAME_OVER}.
 *
 * @param rank position in the ranking, starting at 1; players may share a rank
 * @param name user name of the player
 * @param color color of the player, {@code null} if the client did not see the player in the
 *     game
 * @param own whether it is the own player
 * @param score total score as computed by the server (A-28)
 * @param treasures treasures the player collected
 * @param steps fields the player moved across
 * @param tilesPushed pushes of the player
 * @param blockedPaths paths of other players the player blocked
 * @param achievements names of the achievements, separated by commas, empty without any
 */
public record RankingRow(
        int rank,
        String name,
        PlayerColor color,
        boolean own,
        int score,
        int treasures,
        int steps,
        int tilesPushed,
        int blockedPaths,
        String achievements) {

    /**
     * Validates the line.
     *
     * @throws NullPointerException if the name or the achievements are {@code null}
     */
    public RankingRow {
        Objects.requireNonNull(name, "Name");
        Objects.requireNonNull(achievements, "Achievements");
    }
}
