package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.net.GameMessages.at;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.ANNA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.JULIA_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.net.GameMessages;
import edu.mci.labyrinth.client.viewmodel.GameViewModel.Phase;
import edu.mci.labyrinth.core.PathFinder;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-306")
class GameViewModelMoveTest {

    private static final Position OWN = new Position(1, 2);
    private static final Position TARGET = new Position(1, 3);

    private final GameFixture game = new GameFixture();
    private GameViewModel viewModel;

    @BeforeEach
    void startTheGame() {
        game.start();
        game.positions.put(PlayerColor.RED, OWN);
        viewModel = game.viewModel();
    }

    private void sendMovePhase(Position... reachable) {
        game.server.deliver(game.state(JULIA_ID, TurnState.WAITING_FOR_MOVE,
                Arrays.stream(reachable).map(GameMessages::at).toList()));
    }

    @Test
    @Tag("M-10")
    void highlightsTheFieldsTheServerNamesAsReachable() {
        sendMovePhase(OWN, TARGET);

        assertEquals(Phase.MOVE, viewModel.phaseProperty().get());
        assertEquals(Set.of(OWN, TARGET), viewModel.reachablePositions());
        assertTrue(viewModel.canPassProperty().get());
        assertEquals(GameViewModel.CHOOSE_FIELD_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    @Tag("F-314")
    void computesTheReachableFieldsIfTheServerSendsNone() {
        sendMovePhase();

        Set<Position> expected = new HashSet<>(PathFinder.reachablePositions(game.board, OWN));
        expected.remove(game.position(PlayerColor.BLUE));
        assertEquals(expected, viewModel.reachablePositions());
    }

    @Test
    void highlightsNothingOutsideTheOwnMovePhase() {
        game.server.deliver(game.state(ANNA_ID, TurnState.WAITING_FOR_MOVE,
                List.of(at(6, 6))));

        assertTrue(viewModel.reachablePositions().isEmpty());
        assertFalse(viewModel.canPassProperty().get());
        assertFalse(viewModel.chooseField(new Position(6, 6)));
    }

    @Test
    void movesTheFigureToAChosenField() {
        sendMovePhase(OWN, TARGET);

        assertTrue(viewModel.chooseField(TARGET));

        MoveFigureMessage sent = assertInstanceOf(MoveFigureMessage.class,
                game.server.lastSent());
        assertEquals(at(1, 3), sent.data().targetCoordinates());
        assertTrue(viewModel.waitingForServerProperty().get());
        assertFalse(viewModel.canPassProperty().get());
        assertFalse(viewModel.chooseField(OWN));
        assertEquals(GameViewModel.WAITING_FOR_SERVER_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    void ignoresAFieldThatCannotBeReached() {
        sendMovePhase(OWN, TARGET);
        int sent = game.server.sent().size();

        assertFalse(viewModel.chooseField(new Position(6, 0)));

        assertEquals(sent, game.server.sent().size());
        assertTrue(viewModel.canPassProperty().get());
    }

    @Test
    void staysOnTheOwnField() {
        sendMovePhase(OWN, TARGET);

        viewModel.passMove();

        assertInstanceOf(PassMoveMessage.class, game.server.lastSent());
        assertTrue(viewModel.waitingForServerProperty().get());
    }

    @Test
    @Tag("F-314")
    void staysWhenTheOwnFieldIsChosenButNotListed() {
        sendMovePhase(TARGET);

        assertTrue(viewModel.chooseField(OWN));

        assertInstanceOf(PassMoveMessage.class, game.server.lastSent());
    }

    @Test
    void cannotStayOutsideTheOwnMovePhase() {
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        viewModel.passMove();

        assertFalse(game.server.sent().stream().anyMatch(PassMoveMessage.class::isInstance));
    }

    @Test
    void endsTheMoveWithTheNextTurn() {
        sendMovePhase(OWN, TARGET);
        viewModel.chooseField(TARGET);

        game.positions.put(PlayerColor.RED, TARGET);
        game.nextTurn(ANNA_ID);

        assertFalse(viewModel.waitingForServerProperty().get());
        assertEquals(Phase.WAITING, viewModel.phaseProperty().get());
        assertTrue(viewModel.reachablePositions().isEmpty());
        assertEquals(TARGET, viewModel.figurePositions().get(PlayerColor.RED));
    }

    @Test
    @Tag("F-308")
    void allowsAnotherFieldAfterARejectedMove() {
        sendMovePhase(OWN, TARGET);
        viewModel.chooseField(TARGET);

        game.server.sendError(ErrorCode.POSITION_OCCUPIED, "MOVE_FIGURE");

        assertFalse(viewModel.waitingForServerProperty().get());
        assertTrue(viewModel.canPassProperty().get());
        assertEquals(Set.of(OWN, TARGET), viewModel.reachablePositions());
    }
}
