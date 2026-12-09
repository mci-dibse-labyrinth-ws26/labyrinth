package edu.mci.labyrinth.server.lobby;

import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.RuleValidator;
import edu.mci.labyrinth.protocol.message.command.StartGameMessage;

/**
 * Settings for the next game, validated when the game starts (A-36, V-15).
 *
 * @param rows number of board rows
 * @param cols number of board columns
 * @param maxPlayers maximum number of players
 * @param treasuresPerPlayer number of treasures per player
 * @param gameDurationInSeconds game duration, 0 for unlimited
 * @param bonusSpawnInterval rounds between bonus spawns, 0 to disable
 */
public record GameStartSettings(
    int rows,
    int cols,
    int maxPlayers,
    int treasuresPerPlayer,
    int gameDurationInSeconds,
    int bonusSpawnInterval) {

    /** Fixed server-side turn timeout in seconds (A-21). */
    public static final int TURN_TIMEOUT_IN_SECONDS = 30;

    /**
     * Creates the default game settings according to Pflichtenheft 6.6.
     *
     * @param maxPlayers maximum number of players in the lobby
     * @return default game settings
     */
    public static GameStartSettings defaults(int maxPlayers) {
        return new GameStartSettings(7, 7, maxPlayers, 6, 1800, 3);
    }

    /**
     * Applies the settings requested by the admin.
     * Omitted values retain their defaults.
     *
     * @param request requested game settings
     * @return settings with the requested overrides
     */
    public GameStartSettings withOverrides(StartGameMessage.Data request) {
        return new GameStartSettings(
            request.boardSize().rows(),
            request.boardSize().cols(),
            orDefault(request.maxPlayers(), maxPlayers),
            orDefault(request.treasureCardCount(), treasuresPerPlayer),
            orDefault(request.gameDurationInSeconds(), gameDurationInSeconds),
            orDefault(request.bonusSpawnInterval(), bonusSpawnInterval));
    }

    /**
     * Validates the settings against the actual number of players.
     *
     * @param playerCount actual number of participating players
     * @return validated configuration for board generation
     * @throws edu.mci.labyrinth.core.InvalidConfigException
     *         if the configuration is invalid
     */
    public GameConfig validateForPlayers(int playerCount) {
        RuleValidator.validateConfig(
            rows, cols, playerCount, treasuresPerPlayer,
            maxPlayers, gameDurationInSeconds, bonusSpawnInterval);

        return new GameConfig(rows, cols, playerCount, treasuresPerPlayer);
    }

    private static int orDefault(Integer requested, int defaultValue) {
        return requested != null ? requested : defaultValue;
    }
}
