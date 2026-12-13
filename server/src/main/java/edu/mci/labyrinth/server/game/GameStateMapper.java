package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.protocol.model.Board;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.Tile;
import edu.mci.labyrinth.protocol.model.Treasure;

import java.util.Arrays;

/** Translates immutable core values into protocol values without exposing treasure decks. */
final class GameStateMapper {

    private GameStateMapper() {
    }

    static Coordinates coordinates(Position position) {
        return new Coordinates(position.row(), position.column());
    }

    static Tile tile(edu.mci.labyrinth.core.Tile tile) {
        return new Tile(tile.openings().stream()
            .map(direction -> Direction.valueOf(direction.name())).sorted().toList(),
            tile.rotation(), tile.treasure() == null ? null
                : new Treasure(tile.treasure().id(), tile.treasure().name()),
            tile.bonus() == null ? null : BonusType.valueOf(tile.bonus().name()), tile.fixed());
    }

    static Board board(edu.mci.labyrinth.core.Board board, Push lastPush) {
        return new Board(board.rows(), board.cols(), Arrays.stream(board.tiles())
            .map(row -> Arrays.stream(row).map(GameStateMapper::tile).toList()).toList(),
            tile(board.spareTile()), lastPush);
    }
}
