package edu.mci.labyrinth.client.testdata;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.BoardGenerator;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Tile;
import java.util.Collection;
import java.util.List;

/**
 * Fixed test data for the game view as long as it does not show the state of the server.
 *
 * <p>All values are deterministic: the board comes from {@link BoardGenerator} with
 * {@link #SEED}, so every start shows the same game.
 */
public final class SampleData {

    /** Seed of the sample game. */
    public static final long SEED = 32L;

    private static final List<BonusType> SAMPLE_BONUSES = List.of(BonusType.BEAM, BonusType.SWAP);

    private SampleData() {
    }

    /**
     * Creates a sample game from the core with {@link #SEED} and places two bonuses on it.
     *
     * @param config configuration chosen in the lobby
     * @param players colors of the players in join order
     * @return the starting state of the sample game
     */
    public static GameSetup gameSetup(GameConfig config, List<PlayerColor> players) {
        GameSetup setup = BoardGenerator.generate(config, players, SEED);
        Board board = withSampleBonuses(setup.board(), setup.startPositions().values());
        return new GameSetup(board, setup.players(), setup.startPositions(),
                setup.treasureDecks(), setup.turnOrder());
    }

    private static Board withSampleBonuses(Board board, Collection<Position> corners) {
        Tile[][] tiles = board.tiles();
        int placed = 0;
        int middleRow = board.rows() / 2;
        for (int col = 0; col < board.cols() && placed < SAMPLE_BONUSES.size(); col++) {
            Tile tile = tiles[middleRow][col];
            if (tile.treasure() == null && !corners.contains(new Position(middleRow, col))) {
                tiles[middleRow][col] = new Tile(tile.shape(), tile.rotation(), tile.fixed(),
                        null, SAMPLE_BONUSES.get(placed));
                placed++;
            }
        }
        return new Board(board.rows(), board.cols(), tiles, board.spareTile());
    }
}
