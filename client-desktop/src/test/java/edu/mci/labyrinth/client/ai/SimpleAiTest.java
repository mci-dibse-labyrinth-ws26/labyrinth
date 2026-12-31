package edu.mci.labyrinth.client.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.BoardGenerator;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.core.TileShape;
import edu.mci.labyrinth.core.Treasure;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the simple AI: property tests play random games with fixed seeds, the other tests use a
 * small board on which the best move can be found by hand.
 */
class SimpleAiTest {

    /** Number of turns played per seed. */
    private static final int TURNS = 40;

    private static final int SEEDS = 20;
    private static final Treasure TREASURE = Treasure.of(0);
    private static final Position TOP_LEFT = new Position(0, 0);

    private final SimpleAi ai = new SimpleAi();

    /** Every combination of board size, number of players and seed is one test. */
    static List<Arguments> games() {
        List<Arguments> games = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            games.add(Arguments.of(3, 3, 2, seed));
            games.add(Arguments.of(7, 7, 2, seed));
            games.add(Arguments.of(7, 7, 4, seed));
            games.add(Arguments.of(5, 9, 3, seed));
        }
        // One game on the largest board is enough, it takes the longest.
        games.add(Arguments.of(15, 15, 4, 1L));
        return games;
    }

    @ParameterizedTest(name = "{0} x {1}, {2} players, seed {3}")
    @MethodSource("games")
    @Tag("F-401")
    @Tag("M-08")
    void everyMoveIsLegalAndRepeatable(int rows, int cols, int playerCount, long seed) {
        List<PlayerColor> players = List.of(PlayerColor.values()).subList(0, playerCount);
        GameSetup setup = BoardGenerator.generate(
                new GameConfig(rows, cols, playerCount, 1), players, seed);

        Board board = setup.board();
        Map<PlayerColor, Position> positions = new EnumMap<>(setup.startPositions());
        List<PlayerColor> finders = new ArrayList<>();
        // Nobody has pushed yet, so the first turn also tests a state without a last push.
        Push lastPush = null;

        for (int turn = 0; turn < TURNS; turn++) {
            PlayerColor color = setup.turnOrder().get(turn % playerCount);
            Position home = setup.startPositions().get(color);

            // After finding the only treasure the player has to return home.
            Treasure nextTreasure = null;
            if (!finders.contains(color)) {
                nextTreasure = setup.treasureDecks().get(color).get(0);
            }

            AiGameState state = new AiGameState(
                    board, positions, color, nextTreasure, home, lastPush);
            AiMove move = ai.decide(state);

            assertLegal(state, move);
            assertEquals(move, new SimpleAi().decide(state), "same state, same move");

            // Play the move, so the next turn starts from a new situation.
            PushResult result = TilePusher.pushWithPlayers(
                    board, positions, move.push(), move.rotation(), lastPush);
            board = result.board();
            positions = new EnumMap<>(result.playerPositions());
            positions.put(color, move.target());
            lastPush = result.lastPush();

            if (nextTreasure != null
                    && nextTreasure.equals(board.tileAt(move.target()).treasure())) {
                finders.add(color);
            }
        }
    }

    /** Checks the move against the rules, one rule after the other. */
    private static void assertLegal(AiGameState state, AiMove move) {
        assertNotNull(move);
        assertNotNull(move.push());
        assertNotNull(move.target());
        assertTrue(move.rotation() >= 0 && move.rotation() <= 3, "rotation from 0 to 3");

        // Only odd rows and columns inside the board can be pushed.
        Push push = move.push();
        int size = state.board().cols();
        if (push.direction() == Direction.LEFT || push.direction() == Direction.RIGHT) {
            size = state.board().rows();
        }
        assertTrue(push.index() > 0 && push.index() < size, "index inside the board");
        assertEquals(1, push.index() % 2, "index is odd");

        // The previous push must not be undone.
        if (state.lastPush() != null) {
            assertFalse(state.lastPush().isReversedBy(push), "push undoes the last push");
        }

        // The target must be reachable on the board after the push.
        PushResult result = TilePusher.pushWithPlayers(state.board(), state.positions(),
                push, move.rotation(), state.lastPush());
        Position start = result.playerPositions().get(state.ownColor());
        assertTrue(PathFinder.reachablePositions(result.board(), start).contains(move.target()),
                "target is reachable");

        // No other figure may stand on the target.
        for (PlayerColor color : result.playerPositions().keySet()) {
            if (color != state.ownColor()) {
                assertNotEquals(result.playerPositions().get(color), move.target(),
                        "target is free");
            }
        }
    }

    @Test
    @Tag("F-405")
    void movesToReachableTreasure() {
        Board board = boardWithTreasureAt(new Position(0, 1));

        AiMove move = ai.decide(state(board, TOP_LEFT, TREASURE));

        // Several pushes reach the treasure, the first one wins.
        assertEquals(new AiMove(new Push(1, Direction.RIGHT), 0, new Position(0, 1)), move);
    }

    @Test
    @Tag("F-405")
    void movesAsCloseAsPossibleToUnreachableTreasure() {
        Board board = boardWithTreasureAt(new Position(2, 2));

        AiMove move = ai.decide(state(board, TOP_LEFT, TREASURE));

        // The inserted tile opens the way into row 1, but nothing leads on into row 2.
        assertEquals(new AiMove(new Push(1, Direction.RIGHT), 0, new Position(1, 2)), move);
    }

    @Test
    @Tag("F-405")
    void returnsHomeAfterLastTreasure() {
        Board board = boardWithTreasureAt(new Position(2, 2));

        AiMove move = ai.decide(state(board, new Position(0, 2), null));

        assertEquals(TOP_LEFT, move.target());
    }

    @Test
    @Tag("F-401")
    void doesNotStopOnOccupiedTreasure() {
        Position occupied = new Position(0, 1);
        AiGameState state = new AiGameState(boardWithTreasureAt(occupied),
                Map.of(PlayerColor.RED, TOP_LEFT, PlayerColor.BLUE, occupied),
                PlayerColor.RED, TREASURE, TOP_LEFT, null);

        AiMove move = ai.decide(state);

        assertLegal(state, move);
        assertEquals(TOP_LEFT, move.target());
    }

    @Test
    @Tag("F-405")
    void findsTreasureOnSpareTile() {
        Board board = new Board(3, 3, rowsOnlyTiles(), tile(TREASURE));

        AiMove move = ai.decide(state(board, TOP_LEFT, TREASURE));

        // The spare tile enters at (1, 0), directly below the figure.
        assertEquals(new AiMove(new Push(1, Direction.RIGHT), 0, new Position(1, 0)), move);
    }

    @Test
    @Tag("F-405")
    void doesNotPushTreasureOffTheBoard() {
        // The first push that is tried moves the treasure from (1, 2) onto the spare tile.
        Board board = boardWithTreasureAt(new Position(1, 2));
        AiGameState state = state(board, TOP_LEFT, TREASURE);

        AiMove move = ai.decide(state);

        assertLegal(state, move);
        PushResult result = TilePusher.pushWithPlayers(
                board, state.positions(), move.push(), move.rotation(), null);
        assertNotEquals(TREASURE, result.board().spareTile().treasure());
    }

    /** State with only the own red figure, whose start corner is at the top left. */
    private static AiGameState state(Board board, Position ownPosition, Treasure nextTreasure) {
        return new AiGameState(board, Map.of(PlayerColor.RED, ownPosition),
                PlayerColor.RED, nextTreasure, TOP_LEFT, null);
    }

    private static Board boardWithTreasureAt(Position position) {
        Tile[][] tiles = rowsOnlyTiles();
        tiles[position.row()][position.column()] = tile(TREASURE);
        return new Board(3, 3, tiles, tile(null));
    }

    /** 3 x 3 tiles: figures can walk along a row, but not from one row to another. */
    private static Tile[][] rowsOnlyTiles() {
        Tile[][] tiles = new Tile[3][3];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                tiles[row][col] = tile(null);
            }
        }
        return tiles;
    }

    /** T-junction that is open to the left, right and bottom. */
    private static Tile tile(Treasure treasure) {
        return new Tile(TileShape.T_JUNCTION, 2, false, treasure, null);
    }
}
