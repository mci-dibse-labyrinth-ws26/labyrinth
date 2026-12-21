package edu.mci.labyrinth.client.model;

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
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Translates the game state of the protocol into the model of the game core and back.
 *
 * <p>The client draws the board and computes the preview of a push and the reachable fields
 * with the core (AE-2, M-10), while the server sends the state in the format of the protocol
 * standard. Only fields of the standard are used, so the state of servers of other groups is
 * read the same way (F-314):
 *
 * <ul>
 *   <li>The {@code entrances} of a tile decide its shape and orientation; {@code rotation} is
 *       only kept if it matches them (A-31).</li>
 *   <li>A treasure is identified by its {@code id}; its name may differ between servers.</li>
 * </ul>
 */
public final class GameStateMapper {

    private GameStateMapper() {
    }

    /**
     * Translates a tile of the protocol into a tile of the core.
     *
     * <p>The shape follows from the entrances: two opposite ones make a straight, two adjacent
     * ones a corner and three a T-junction. If the rotation sent by the server fits the
     * entrances it is kept, otherwise the rotation of the core for these entrances is used.
     *
     * @param tile tile as sent by the server
     * @return the same tile in the core model
     * @throws IllegalArgumentException if the entrances form none of the three shapes
     */
    public static Tile tile(edu.mci.labyrinth.protocol.model.Tile tile) {
        Objects.requireNonNull(tile, "Tile");
        Set<Direction> openings = EnumSet.noneOf(Direction.class);
        for (edu.mci.labyrinth.protocol.model.Direction entrance : tile.entrances()) {
            openings.add(direction(entrance));
        }
        Treasure treasure = tile.treasure() == null ? null : treasure(tile.treasure());
        BonusType bonus = tile.bonus() == null ? null : bonus(tile.bonus());
        for (TileShape shape : TileShape.values()) {
            if (shape.baseOpenings().size() != openings.size()) {
                continue;
            }
            if (shape.openings(tile.rotation()).equals(openings)) {
                return new Tile(shape, tile.rotation(), tile.isFixed(), treasure, bonus);
            }
            for (int rotation = 0; rotation < 4; rotation++) {
                if (shape.openings(rotation).equals(openings)) {
                    return new Tile(shape, rotation, tile.isFixed(), treasure, bonus);
                }
            }
        }
        throw new IllegalArgumentException("Entrances " + tile.entrances()
                + " form no known tile shape");
    }

    /**
     * Translates the board of a {@code GAME_STATE_UPDATE} into a board of the core.
     *
     * @param board board as sent by the server, tiles accessed as {@code tiles[row][column]}
     * @return the same board with the same spare tile in the core model
     * @throws IllegalArgumentException if the size does not match the tiles, the size is not
     *     allowed (A-01) or a tile has no known shape
     */
    public static Board board(edu.mci.labyrinth.protocol.model.Board board) {
        Objects.requireNonNull(board, "Board");
        List<List<edu.mci.labyrinth.protocol.model.Tile>> rows = board.tiles();
        if (rows.size() != board.rows()) {
            throw new IllegalArgumentException("Board has " + rows.size() + " rows, expected "
                    + board.rows());
        }
        Tile[][] tiles = new Tile[board.rows()][];
        for (int row = 0; row < board.rows(); row++) {
            List<edu.mci.labyrinth.protocol.model.Tile> line = rows.get(row);
            if (line.size() != board.cols()) {
                throw new IllegalArgumentException("Row " + row + " has " + line.size()
                        + " tiles, expected " + board.cols());
            }
            tiles[row] = line.stream().map(GameStateMapper::tile).toArray(Tile[]::new);
        }
        return new Board(board.rows(), board.cols(), tiles, tile(board.spareTile()));
    }

    /**
     * Translates a treasure by its identifier; the name of the core is used.
     *
     * @param treasure treasure as sent by the server
     * @return the treasure of the core with the same identifier
     */
    public static Treasure treasure(edu.mci.labyrinth.protocol.model.Treasure treasure) {
        return Treasure.of(treasure.id());
    }

    /**
     * Translates a bonus type.
     *
     * @param bonus bonus type of the protocol
     * @return the bonus type of the core with the same name
     */
    public static BonusType bonus(edu.mci.labyrinth.protocol.model.BonusType bonus) {
        return BonusType.valueOf(bonus.name());
    }

    /**
     * Translates a player color.
     *
     * @param color player color of the protocol
     * @return the player color of the core with the same name
     */
    public static PlayerColor color(edu.mci.labyrinth.protocol.model.PlayerColor color) {
        return PlayerColor.valueOf(color.name());
    }

    /**
     * Translates a direction.
     *
     * @param direction direction of the protocol
     * @return the direction of the core with the same name
     */
    public static Direction direction(edu.mci.labyrinth.protocol.model.Direction direction) {
        return Direction.valueOf(direction.name());
    }

    /**
     * Translates coordinates of the protocol into a position of the core.
     *
     * @param coordinates row and column as sent by the server
     * @return the same field as position
     */
    public static Position position(Coordinates coordinates) {
        return new Position(coordinates.row(), coordinates.column());
    }

    /**
     * Translates a position of the core into coordinates of the protocol.
     *
     * @param position field on the board
     * @return the same field as coordinates
     */
    public static Coordinates coordinates(Position position) {
        return new Coordinates(position.row(), position.column());
    }

    /**
     * Translates the {@code lastPush} of a board into a push of the core.
     *
     * <p>{@code RIGHT} and {@code LEFT} move a row, so the row index is used; {@code DOWN} and
     * {@code UP} move a column, so the column index is used (A-30).
     *
     * @param push the push as sent by the server
     * @return index of the moved row or column with the direction
     */
    public static Push push(edu.mci.labyrinth.protocol.model.Push push) {
        Direction direction = direction(push.direction());
        int index = switch (direction) {
            case LEFT, RIGHT -> push.rowIndex();
            case UP, DOWN -> push.columnIndex();
        };
        return new Push(index, direction);
    }

    /**
     * Translates a push of the core into the data of a {@code PUSH_TILE} command.
     *
     * <p>The insertion position is the edge field where the spare tile enters: a push to the
     * right enters in column 0, to the left in the last column, downwards in row 0 and upwards
     * in the last row (A-30).
     *
     * @param push index and direction of the push
     * @param rotation orientation of the spare tile from 0 to 3, as the server counts it
     * @param rows number of rows of the board
     * @param cols number of columns of the board
     * @return the push as the protocol sends it
     */
    public static edu.mci.labyrinth.protocol.model.Push command(Push push, int rotation,
            int rows, int cols) {
        Objects.requireNonNull(push, "Push");
        int row;
        int column;
        switch (push.direction()) {
            case RIGHT -> {
                row = push.index();
                column = 0;
            }
            case LEFT -> {
                row = push.index();
                column = cols - 1;
            }
            case DOWN -> {
                row = 0;
                column = push.index();
            }
            default -> {
                row = rows - 1;
                column = push.index();
            }
        }
        return new edu.mci.labyrinth.protocol.model.Push(row, column, rotation,
                edu.mci.labyrinth.protocol.model.Direction.valueOf(push.direction().name()));
    }
}
