package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.viewmodel.GameFixture.ANNA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.JULIA_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.viewmodel.GameViewModel.Phase;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.model.GameOverReason;
import edu.mci.labyrinth.protocol.model.GameStats;
import edu.mci.labyrinth.protocol.model.RankingEntry;
import edu.mci.labyrinth.protocol.model.ScoreBreakdown;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-310")
class GameViewModelResultTest {

    private final GameFixture game = new GameFixture();

    private static GameOverMessage result(GameOverReason reason, String winner) {
        return new GameOverMessage(new GameOverMessage.Data(reason, winner, List.of(
                new RankingEntry(1, ANNA_ID, "Anna", 48, new GameStats(17, 6, 3, 2,
                        List.of("LAEUFER", "BLOCKER")), true, false, new ScoreBreakdown(40, 8)),
                new RankingEntry(2, JULIA_ID, "Julia", 20, new GameStats(9, 6, 2, 0,
                        List.of()), true, false, new ScoreBreakdown(20, 0)),
                new RankingEntry(3, "p9", "Chris", 0, new GameStats(0, 1, 0, 0, List.of()),
                        false, true, new ScoreBreakdown(0, 0)))));
    }

    @Test
    void showsTheRankingWithTheKeyFiguresOfEveryPlayer() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);

        game.server.deliver(result(GameOverReason.HOME_REACHED_ALL_TREASURES, ANNA_ID));

        assertTrue(viewModel.gameOverProperty().get());
        assertEquals(List.of(
                new RankingRow(1, "Anna", PlayerColor.BLUE, false, 48, 3, 17, 6, 2,
                        "LAEUFER, BLOCKER"),
                new RankingRow(2, "Julia", PlayerColor.RED, true, 20, 2, 9, 6, 0, ""),
                new RankingRow(3, "Chris", null, false, 0, 0, 0, 1, 0, "")),
                viewModel.ranking());
        assertEquals("Anna hat alle Schätze gefunden und ist zurück in der Startecke.",
                viewModel.resultTextProperty().get());
        List<String> events = viewModel.events();
        assertEquals("Spielende: " + viewModel.resultTextProperty().get(),
                events.get(events.size() - 1));
    }

    @Test
    void congratulatesTheOwnPlayer() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        game.server.deliver(result(GameOverReason.TIME_UP, JULIA_ID));

        assertEquals("Die Spielzeit ist abgelaufen. Du hast gewonnen!",
                viewModel.resultTextProperty().get());
    }

    @Test
    void endsTheInputOfTheOwnTurn() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(new Push(1, Direction.RIGHT));

        game.server.deliver(result(GameOverReason.TIME_UP, ANNA_ID));

        assertEquals(Phase.OVER, viewModel.phaseProperty().get());
        assertNull(viewModel.selectedPushProperty().get());
        assertEquals(game.board, viewModel.boardProperty().get());
        assertFalse(viewModel.canRotateProperty().get());
        assertFalse(viewModel.canPushProperty().get());
        assertFalse(viewModel.selectInsertion(new Push(3, Direction.RIGHT)));
        assertNull(viewModel.currentPlayerProperty().get());
        assertEquals("0:00", viewModel.turnTimeTextProperty().get());
        assertEquals(GameViewModel.GAME_OVER_TEXT, viewModel.statusTextProperty().get());
    }

    @Test
    void showsAResultThatArrivedBeforeTheView() {
        game.start();
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);
        game.server.deliver(result(GameOverReason.TOO_FEW_PLAYERS, JULIA_ID));

        GameViewModel viewModel = game.viewModel();

        assertTrue(viewModel.gameOverProperty().get());
        assertEquals(Phase.OVER, viewModel.phaseProperty().get());
        assertEquals(3, viewModel.ranking().size());
        assertEquals(PlayerColor.BLUE, viewModel.ranking().get(0).color());
    }
}
