package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.viewmodel.GameFixture.ANNA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.JULIA_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.GameStateMapper;
import edu.mci.labyrinth.client.viewmodel.GameViewModel.Phase;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.Tile;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-306")
class GameViewModelPushTest {

    private static final Push ROW_ONE_RIGHT = new Push(1, Direction.RIGHT);

    private final GameFixture game = new GameFixture();
    private GameViewModel viewModel;

    @BeforeEach
    void startTheGame() {
        game.start();
        // Julia stands in the first movable row, so pushes into it move her.
        game.positions.put(PlayerColor.RED, new Position(1, 2));
        viewModel = game.viewModel();
    }

    private PushResult pushed(Push push, int rotation) {
        return TilePusher.pushWithPlayers(game.board, game.positions, push, rotation, null);
    }

    @Test
    void offersThePushOnlyInTheOwnPushPhase() {
        game.send(ANNA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(Phase.WAITING, viewModel.phaseProperty().get());
        assertFalse(viewModel.canRotateProperty().get());
        assertFalse(viewModel.selectInsertion(ROW_ONE_RIGHT));
        assertEquals("Anna ist am Zug.", viewModel.statusTextProperty().get());

        game.nextTurn(JULIA_ID);

        assertEquals(Phase.PUSH, viewModel.phaseProperty().get());
        assertTrue(viewModel.canRotateProperty().get());
        assertFalse(viewModel.canPushProperty().get());
        assertEquals(GameViewModel.CHOOSE_PUSH_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    void turnsTheSpareTileBothWays() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        int start = game.board.spareTile().rotation();

        viewModel.rotateSpareTile();
        assertEquals((start + 1) % 4, viewModel.spareTileProperty().get().rotation());

        viewModel.rotateSpareTileBack();
        viewModel.rotateSpareTileBack();
        assertEquals((start + 3) % 4, viewModel.spareTileProperty().get().rotation());
    }

    @Test
    void keepsTheSpareTileOfOthersAsItIs() {
        game.send(ANNA_ID, TurnState.WAITING_FOR_PUSH);

        viewModel.rotateSpareTile();

        assertEquals(game.board.spareTile(), viewModel.spareTileProperty().get());
    }

    @Test
    @Tag("M-10")
    void showsTheBoardAfterTheChosenPushAsPreview() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        int rotation = game.board.spareTile().rotation();

        assertTrue(viewModel.selectInsertion(ROW_ONE_RIGHT));

        PushResult expected = pushed(ROW_ONE_RIGHT, rotation);
        assertEquals(ROW_ONE_RIGHT, viewModel.selectedPushProperty().get());
        assertEquals(expected.board(), viewModel.boardProperty().get());
        assertEquals(new Position(1, 3), viewModel.figurePositions().get(PlayerColor.RED));
        assertTrue(viewModel.canPushProperty().get());
        assertEquals(GameViewModel.CONFIRM_PUSH_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    @Tag("M-10")
    void turnsTheTileInThePreview() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        int rotation = game.board.spareTile().rotation();
        viewModel.selectInsertion(ROW_ONE_RIGHT);

        viewModel.rotateSpareTile();

        assertEquals(pushed(ROW_ONE_RIGHT, (rotation + 1) % 4).board(),
                viewModel.boardProperty().get());
    }

    @Test
    @Tag("M-10")
    void marksTheFieldsTheOwnFigureReachesAfterThePush() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        assertTrue(viewModel.reachablePositions().isEmpty());

        viewModel.selectInsertion(new Push(3, Direction.LEFT));

        PushResult preview = pushed(new Push(3, Direction.LEFT),
                game.board.spareTile().rotation());
        Set<Position> expected = new HashSet<>(PathFinder.reachablePositions(preview.board(),
                preview.playerPositions().get(PlayerColor.RED)));
        expected.remove(preview.playerPositions().get(PlayerColor.BLUE));
        assertEquals(expected, viewModel.reachablePositions());
        assertTrue(viewModel.reachablePositions().contains(new Position(1, 2)));
    }

    @Test
    void showsTheBoardOfTheServerAgainWhenTheTurnEnds() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        Board before = game.board;
        viewModel.selectInsertion(ROW_ONE_RIGHT);

        game.nextTurn(ANNA_ID);

        assertNull(viewModel.selectedPushProperty().get());
        assertEquals(before, viewModel.boardProperty().get());
        assertEquals(new Position(1, 2), viewModel.figurePositions().get(PlayerColor.RED));
        assertTrue(viewModel.reachablePositions().isEmpty());
    }

    @Test
    void keepsTheChoiceWhenTheSameStateArrivesAgain() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.rotateSpareTile();
        Board preview = viewModel.boardProperty().get();

        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(ROW_ONE_RIGHT, viewModel.selectedPushProperty().get());
        assertEquals(preview, viewModel.boardProperty().get());
    }

    @Test
    @Tag("F-305")
    void blocksTheOppositeOfTheLastPush() {
        game.push(new Push(3, Direction.RIGHT), 0);
        game.nextTurn(JULIA_ID);

        Push blocked = new Push(3, Direction.LEFT);
        assertEquals(blocked, viewModel.blockedPushProperty().get());
        assertFalse(viewModel.selectInsertion(blocked));
        assertNull(viewModel.selectedPushProperty().get());
        assertTrue(viewModel.selectInsertion(new Push(3, Direction.RIGHT)));
    }

    @Test
    void acceptsOnlyInsertionPoints() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertFalse(viewModel.selectInsertion(new Push(2, Direction.RIGHT)));
        assertFalse(viewModel.selectInsertion(new Push(7, Direction.DOWN)));
        assertFalse(viewModel.selectInsertion(null));
        assertNull(viewModel.selectedPushProperty().get());
    }

    @Test
    void sendsThePushWithTheChosenOrientation() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        int rotation = game.board.spareTile().rotation();
        viewModel.selectInsertion(new Push(3, Direction.LEFT));
        viewModel.rotateSpareTile();
        viewModel.rotateSpareTile();

        viewModel.confirmPush();

        PushTileMessage sent = assertInstanceOf(PushTileMessage.class, game.server.lastSent());
        assertEquals(new edu.mci.labyrinth.protocol.model.Push(3, 6, (rotation + 2) % 4,
                edu.mci.labyrinth.protocol.model.Direction.LEFT), sent.data());
        assertTrue(viewModel.waitingForServerProperty().get());
        assertFalse(viewModel.canPushProperty().get());
        assertFalse(viewModel.canRotateProperty().get());
        assertEquals(GameViewModel.WAITING_FOR_SERVER_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    void sendsNothingWithoutAChosenInsertionPoint() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        int sent = game.server.sent().size();

        viewModel.confirmPush();

        assertEquals(sent, game.server.sent().size());
        assertFalse(viewModel.waitingForServerProperty().get());
    }

    @Test
    @Tag("F-314")
    void countsTheOrientationAsTheServerDoes() {
        // A server that sends a corner open to the right and downwards with rotation 0.
        GameStateUpdateMessage.Data state = game.state(JULIA_ID, TurnState.WAITING_FOR_PUSH,
                List.of()).data();
        Tile spare = new Tile(List.of(edu.mci.labyrinth.protocol.model.Direction.RIGHT,
                edu.mci.labyrinth.protocol.model.Direction.DOWN), 0, null, null, false);
        edu.mci.labyrinth.protocol.model.Board board = new edu.mci.labyrinth.protocol.model.Board(
                7, 7, state.board().tiles(), spare, null);
        game.server.deliver(new GameStateUpdateMessage(new GameStateUpdateMessage.Data(board,
                state.players(), state.currentTurnInfo())));

        viewModel.rotateSpareTile();
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.confirmPush();

        assertEquals(GameStateMapper.tile(spare).withRotation(2),
                viewModel.spareTileProperty().get());
        PushTileMessage sent = assertInstanceOf(PushTileMessage.class, game.server.lastSent());
        assertEquals(1, sent.data().rotation());
    }

    @Test
    void endsTheWaitingWithTheNextPhase() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.confirmPush();

        game.push(ROW_ONE_RIGHT, game.board.spareTile().rotation());
        game.send(JULIA_ID, TurnState.WAITING_FOR_MOVE);

        assertFalse(viewModel.waitingForServerProperty().get());
        assertNull(viewModel.selectedPushProperty().get());
        assertEquals(game.board, viewModel.boardProperty().get());
        assertEquals(Phase.MOVE, viewModel.phaseProperty().get());
    }

    @Test
    void keepsWaitingWhileTheStateOfTheSamePhaseArrives() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.confirmPush();

        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertTrue(viewModel.waitingForServerProperty().get());
        assertFalse(viewModel.canPushProperty().get());
    }

    @Test
    @Tag("F-308")
    void allowsAnotherTryAfterARejectedPush() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.confirmPush();

        game.server.sendError(ErrorCode.INVALID_PUSH, "PUSH_TILE");

        assertFalse(viewModel.waitingForServerProperty().get());
        assertTrue(viewModel.canPushProperty().get());
        assertEquals(ROW_ONE_RIGHT, viewModel.selectedPushProperty().get());
    }

    @Test
    void skipsTheBonusPhaseOfTheOwnTurn() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(ROW_ONE_RIGHT);
        viewModel.confirmPush();

        game.push(ROW_ONE_RIGHT, game.board.spareTile().rotation());
        game.send(JULIA_ID, TurnState.WAITING_FOR_BONUS_USE);

        assertInstanceOf(PassMoveMessage.class, game.server.lastSent());
        assertTrue(viewModel.waitingForServerProperty().get());
        assertEquals(Phase.WAITING, viewModel.phaseProperty().get());

        game.send(JULIA_ID, TurnState.WAITING_FOR_MOVE);

        assertFalse(viewModel.waitingForServerProperty().get());
        assertEquals(Phase.MOVE, viewModel.phaseProperty().get());
    }

    @Test
    void skipsEachBonusPhaseOnlyOnce() {
        game.push(ROW_ONE_RIGHT, 0);
        game.send(JULIA_ID, TurnState.WAITING_FOR_BONUS_USE);
        game.server.sendError(ErrorCode.INVALID_TURN_PHASE, "PASS_MOVE");

        game.send(JULIA_ID, TurnState.WAITING_FOR_BONUS_USE);

        assertEquals(1, game.server.sent().stream()
                .filter(PassMoveMessage.class::isInstance).count());
    }

    @Test
    void leavesTheBonusPhaseOfOthersToThem() {
        game.push(ROW_ONE_RIGHT, 0);

        game.send(ANNA_ID, TurnState.WAITING_FOR_BONUS_USE);

        assertFalse(game.server.sent().stream().anyMatch(PassMoveMessage.class::isInstance));
    }
}
