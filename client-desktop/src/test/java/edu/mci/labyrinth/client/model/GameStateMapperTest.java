package edu.mci.labyrinth.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.TileShape;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.model.Coordinates;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class GameStateMapperTest {

    private static final edu.mci.labyrinth.protocol.model.Direction UP =
            edu.mci.labyrinth.protocol.model.Direction.UP;
    private static final edu.mci.labyrinth.protocol.model.Direction DOWN =
            edu.mci.labyrinth.protocol.model.Direction.DOWN;
    private static final edu.mci.labyrinth.protocol.model.Direction LEFT =
            edu.mci.labyrinth.protocol.model.Direction.LEFT;
    private static final edu.mci.labyrinth.protocol.model.Direction RIGHT =
            edu.mci.labyrinth.protocol.model.Direction.RIGHT;

    private static edu.mci.labyrinth.protocol.model.Tile wireTile(int rotation,
            edu.mci.labyrinth.protocol.model.Direction... entrances) {
        return new edu.mci.labyrinth.protocol.model.Tile(List.of(entrances), rotation, null, null,
                false);
    }

    @Test
    @Tag("F-305")
    void recognizesEveryShapeFromItsEntrances() {
        assertEquals(TileShape.STRAIGHT, GameStateMapper.tile(wireTile(0, UP, DOWN)).shape());
        assertEquals(TileShape.CORNER, GameStateMapper.tile(wireTile(0, UP, RIGHT)).shape());
        assertEquals(TileShape.T_JUNCTION,
                GameStateMapper.tile(wireTile(0, LEFT, UP, RIGHT)).shape());
    }

    @Test
    @Tag("F-305")
    void keepsTheOpeningsOfEveryOrientation() {
        for (TileShape shape : TileShape.values()) {
            for (int rotation = 0; rotation < 4; rotation++) {
                List<edu.mci.labyrinth.protocol.model.Direction> entrances = new ArrayList<>();
                shape.openings(rotation).forEach(direction -> entrances.add(
                        edu.mci.labyrinth.protocol.model.Direction.valueOf(direction.name())));
                Tile tile = GameStateMapper.tile(new edu.mci.labyrinth.protocol.model.Tile(
                        entrances, rotation, null, null, false));

                assertEquals(shape, tile.shape());
                assertEquals(rotation, tile.rotation(), shape + " " + rotation);
                assertEquals(shape.openings(rotation), tile.openings());
            }
        }
    }

    @Test
    @Tag("F-314")
    void trustsTheEntrancesMoreThanTheRotation() {
        // A corner open to the right and downwards, sent with a rotation that does not fit.
        Tile tile = GameStateMapper.tile(wireTile(0, RIGHT, DOWN));

        assertEquals(TileShape.CORNER, tile.shape());
        assertEquals(EnumSet.of(Direction.RIGHT, Direction.DOWN), tile.openings());
        assertEquals(1, tile.rotation());
    }

    @Test
    @Tag("F-314")
    void keepsTheRotationOfTheServerForAStraightTurnedHalfway() {
        assertEquals(2, GameStateMapper.tile(wireTile(2, UP, DOWN)).rotation());
    }

    @Test
    @Tag("F-314")
    void rejectsEntrancesWithoutShape() {
        assertThrows(IllegalArgumentException.class,
                () -> GameStateMapper.tile(wireTile(0, UP)));
        assertThrows(IllegalArgumentException.class,
                () -> GameStateMapper.tile(wireTile(0, UP, DOWN, LEFT, RIGHT)));
    }

    @Test
    @Tag("F-314")
    void identifiesTreasuresByIdOnly() {
        edu.mci.labyrinth.protocol.model.Tile tile = new edu.mci.labyrinth.protocol.model.Tile(
                List.of(UP, DOWN), 0, new edu.mci.labyrinth.protocol.model.Treasure(1, "Crown"),
                null, true);

        Tile mapped = GameStateMapper.tile(tile);

        assertEquals(Treasure.of(1), mapped.treasure());
        assertTrue(mapped.fixed());
        assertNull(mapped.bonus());
    }

    @Test
    @Tag("F-305")
    void keepsTheBonusOfATile() {
        edu.mci.labyrinth.protocol.model.Tile tile = new edu.mci.labyrinth.protocol.model.Tile(
                List.of(UP, RIGHT), 0, null, edu.mci.labyrinth.protocol.model.BonusType.SWAP,
                false);

        assertEquals(BonusType.SWAP, GameStateMapper.tile(tile).bonus());
    }

    @Test
    @Tag("F-305")
    void readsTheBoardRowByRow() {
        List<List<edu.mci.labyrinth.protocol.model.Tile>> rows = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            List<edu.mci.labyrinth.protocol.model.Tile> line = new ArrayList<>();
            for (int col = 0; col < 5; col++) {
                line.add(row == 1 && col == 4 ? wireTile(0, LEFT, UP, RIGHT) : wireTile(0, UP,
                        DOWN));
            }
            rows.add(line);
        }
        edu.mci.labyrinth.protocol.model.Board wire = new edu.mci.labyrinth.protocol.model.Board(
                3, 5, rows, wireTile(0, UP, RIGHT), null);

        Board board = GameStateMapper.board(wire);

        assertEquals(3, board.rows());
        assertEquals(5, board.cols());
        assertEquals(TileShape.T_JUNCTION, board.tileAt(new Position(1, 4)).shape());
        assertEquals(TileShape.STRAIGHT, board.tileAt(new Position(1, 3)).shape());
        assertEquals(TileShape.CORNER, board.spareTile().shape());
    }

    @Test
    void rejectsABoardWhoseSizeDoesNotMatchItsTiles() {
        List<List<edu.mci.labyrinth.protocol.model.Tile>> rows = List.of(
                List.of(wireTile(0, UP, DOWN), wireTile(0, UP, DOWN), wireTile(0, UP, DOWN)),
                List.of(wireTile(0, UP, DOWN), wireTile(0, UP, DOWN), wireTile(0, UP, DOWN)),
                List.of(wireTile(0, UP, DOWN), wireTile(0, UP, DOWN)));

        assertThrows(IllegalArgumentException.class, () -> GameStateMapper.board(
                new edu.mci.labyrinth.protocol.model.Board(3, 3, rows, wireTile(0, UP, DOWN),
                        null)));
        assertThrows(IllegalArgumentException.class, () -> GameStateMapper.board(
                new edu.mci.labyrinth.protocol.model.Board(5, 3, rows, wireTile(0, UP, DOWN),
                        null)));
    }

    @Test
    void translatesColorsAndFields() {
        assertEquals(PlayerColor.YELLOW,
                GameStateMapper.color(edu.mci.labyrinth.protocol.model.PlayerColor.YELLOW));
        assertEquals(new Position(2, 4), GameStateMapper.position(new Coordinates(2, 4)));
        assertEquals(new Coordinates(2, 4), GameStateMapper.coordinates(new Position(2, 4)));
    }

    @Test
    @Tag("F-305")
    void readsTheMovedRowOrColumnOfTheLastPush() {
        assertEquals(new Push(3, Direction.RIGHT), GameStateMapper.push(
                new edu.mci.labyrinth.protocol.model.Push(3, 0, 1, RIGHT)));
        assertEquals(new Push(3, Direction.LEFT), GameStateMapper.push(
                new edu.mci.labyrinth.protocol.model.Push(3, 6, 0, LEFT)));
        assertEquals(new Push(5, Direction.DOWN), GameStateMapper.push(
                new edu.mci.labyrinth.protocol.model.Push(0, 5, 0, DOWN)));
        assertEquals(new Push(1, Direction.UP), GameStateMapper.push(
                new edu.mci.labyrinth.protocol.model.Push(6, 1, 2, UP)));
    }

    @Test
    @Tag("F-306")
    void entersThePushAtTheEdgeOfTheBoard() {
        assertEquals(new edu.mci.labyrinth.protocol.model.Push(3, 0, 1, RIGHT),
                GameStateMapper.command(new Push(3, Direction.RIGHT), 1, 7, 9));
        assertEquals(new edu.mci.labyrinth.protocol.model.Push(3, 8, 0, LEFT),
                GameStateMapper.command(new Push(3, Direction.LEFT), 0, 7, 9));
        assertEquals(new edu.mci.labyrinth.protocol.model.Push(0, 5, 2, DOWN),
                GameStateMapper.command(new Push(5, Direction.DOWN), 2, 7, 9));
        assertEquals(new edu.mci.labyrinth.protocol.model.Push(6, 5, 3, UP),
                GameStateMapper.command(new Push(5, Direction.UP), 3, 7, 9));
    }

    @Test
    @Tag("F-306")
    void readsItsOwnCommandBackAsTheSamePush() {
        for (Push push : List.of(new Push(1, Direction.RIGHT), new Push(3, Direction.LEFT),
                new Push(5, Direction.DOWN), new Push(1, Direction.UP))) {
            assertEquals(push, GameStateMapper.push(GameStateMapper.command(push, 0, 7, 7)));
        }
    }
}
