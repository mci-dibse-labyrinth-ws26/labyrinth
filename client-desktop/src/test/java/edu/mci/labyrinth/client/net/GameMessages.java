package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.model.Board;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.CurrentTurnInfo;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.PlayerColor;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.Tile;
import edu.mci.labyrinth.protocol.model.Treasure;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.util.Arrays;
import java.util.List;

/**
 * Builds the game messages of a server from the model of the core, for tests of the client.
 */
public final class GameMessages {

    private GameMessages() {
    }

    /** Translates a tile of the core as a server would send it. */
    public static Tile tile(edu.mci.labyrinth.core.Tile tile) {
        return new Tile(tile.openings().stream()
                .map(direction -> Direction.valueOf(direction.name())).sorted().toList(),
                tile.rotation(),
                tile.treasure() == null ? null
                        : new Treasure(tile.treasure().id()),
                tile.bonus() == null ? null : BonusType.valueOf(tile.bonus().name()),
                tile.fixed());
    }

    /** Translates a board of the core as a server would send it. */
    public static Board board(edu.mci.labyrinth.core.Board board, Push lastPush) {
        return new Board(board.rows(), board.cols(), Arrays.stream(board.tiles())
                .map(row -> Arrays.stream(row).map(GameMessages::tile).toList()).toList(),
                tile(board.spareTile()), lastPush);
    }

    /** Returns the coordinates of a field. */
    public static Coordinates at(int row, int column) {
        return new Coordinates(row, column);
    }

    /** Returns the coordinates of a position of the core. */
    public static Coordinates at(Position position) {
        return new Coordinates(position.row(), position.column());
    }

    /** Creates a connected human player without bonuses. */
    public static GamePlayer player(String id, String name, PlayerColor color,
            Coordinates position, Coordinates home, int remainingTreasures) {
        return new GamePlayer(id, name, color, position, home, remainingTreasures, List.of(),
                true, false, false);
    }

    /** Creates a complete game state. */
    public static GameStateUpdateMessage state(Board board, List<GamePlayer> players,
            String activePlayerId, TurnState phase, String turnEndTime,
            List<Coordinates> reachable) {
        return new GameStateUpdateMessage(new GameStateUpdateMessage.Data(board, players,
                new CurrentTurnInfo(activePlayerId, phase, turnEndTime, reachable, null,
                        phase == TurnState.WAITING_FOR_PUSH ? 1 : 0)));
    }
}
