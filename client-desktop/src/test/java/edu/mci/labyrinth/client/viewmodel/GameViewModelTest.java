package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.testdata.SampleData;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Push;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-305")
class GameViewModelTest {

    private static final List<PlayerColor> COLORS =
            List.of(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN);

    private final Navigator navigator = new Navigator(Screen.GAME);
    private final ClientSession session = new ClientSession();

    private GameSetup startGame(int rows, int cols) {
        GameConfig config = new GameConfig(rows, cols, COLORS.size(), 6);
        GameSetup setup = SampleData.gameSetup(config, COLORS);
        session.players().setAll(
                new PlayerInfo("Julia", PlayerColor.RED, true, false, true),
                new PlayerInfo("Anna", PlayerColor.BLUE, false, false, true));
        session.ownColorProperty().set(PlayerColor.RED);
        session.gameSetupProperty().set(setup);
        return setup;
    }

    @Test
    void showsBoardAndSpareTileOfTheGame() {
        GameSetup setup = startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(setup.board(), viewModel.boardProperty().get());
        assertEquals(setup.board().spareTile(), viewModel.spareTileProperty().get());
    }

    @Test
    void placesFiguresOnTheirStartCorners() {
        GameSetup setup = startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(setup.startPositions(), viewModel.figurePositions());
        assertEquals(setup.startPositions(), viewModel.homePositions());
    }

    @Test
    void showsTheRemainingTreasuresOfEveryPlayer() {
        startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        for (PlayerColor color : COLORS) {
            assertEquals(6, viewModel.remainingTreasures().get(color), color.name());
        }
    }

    @Test
    @Tag("NF-06")
    void showsOnlyTheOwnTarget() {
        GameSetup setup = startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(setup.treasureDecks().get(PlayerColor.RED).get(0),
                viewModel.ownTargetProperty().get());
        assertEquals(PlayerColor.RED, viewModel.ownColorProperty().get());
    }

    @Test
    void hasNoTargetWithoutOwnColor() {
        startGame(7, 7);
        session.ownColorProperty().set(null);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertNull(viewModel.ownTargetProperty().get());
    }

    @Test
    void namesPlayersMissingFromTheSessionByColor() {
        startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(List.of("Julia", "Anna", "Grün"),
                viewModel.players().stream().map(PlayerInfo::name).toList());
    }

    @Test
    void startsWithTheFirstPlayerOfTheTurnOrder() {
        GameSetup setup = startGame(7, 7);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(setup.turnOrder().get(0), viewModel.currentPlayerProperty().get());
        assertEquals(2, viewModel.events().size());
        assertTrue(viewModel.events().get(1).endsWith("ist am Zug."));
    }

    @Test
    void showsTurnAndGameTime() {
        startGame(7, 7);
        session.gameDurationSecondsProperty().set(1800);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(30, viewModel.turnSecondsLeftProperty().get());
        assertEquals("0:30", viewModel.turnTimeTextProperty().get());
        assertEquals(1800, viewModel.gameSecondsLeftProperty().get());
        assertEquals("30:00", viewModel.gameTimeTextProperty().get());
    }

    @Test
    void showsAnUnlimitedGameTime() {
        startGame(7, 7);
        session.gameDurationSecondsProperty().set(0);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals("unbegrenzt", viewModel.gameTimeTextProperty().get());
    }

    @Test
    void formatsSeconds() {
        assertEquals("0:00", GameViewModel.formatSeconds(0));
        assertEquals("0:05", GameViewModel.formatSeconds(5));
        assertEquals("120:00", GameViewModel.formatSeconds(7200));
        assertThrows(IllegalArgumentException.class, () -> GameViewModel.formatSeconds(-1));
    }

    @Test
    void hasTwelveInsertionPointsOnTheDefaultBoard() {
        List<Push> pushes = GameViewModel.insertionPoints(7, 7);

        assertEquals(12, pushes.size());
        assertTrue(pushes.contains(new Push(3, Direction.RIGHT)));
        assertTrue(pushes.contains(new Push(5, Direction.UP)));
        assertFalse(pushes.contains(new Push(2, Direction.RIGHT)));
    }

    @Test
    void countsInsertionPointsForEveryBoardSize() {
        assertEquals(4, GameViewModel.insertionPoints(3, 3).size());
        assertEquals(28, GameViewModel.insertionPoints(15, 15).size());
        assertEquals(2 * (15 / 2 + 5 / 2), GameViewModel.insertionPoints(15, 5).size());
    }

    @Test
    void offersTheInsertionPointsOfTheLargestBoard() {
        startGame(15, 15);

        GameViewModel viewModel = new GameViewModel(navigator, session);

        assertEquals(15, viewModel.boardProperty().get().rows());
        assertEquals(28, viewModel.insertionPoints().size());
    }

    @Test
    void namesEveryColorInGerman() {
        assertEquals("Rot", GameViewModel.colorName(PlayerColor.RED));
        assertEquals("Blau", GameViewModel.colorName(PlayerColor.BLUE));
        assertEquals("Grün", GameViewModel.colorName(PlayerColor.GREEN));
        assertEquals("Gelb", GameViewModel.colorName(PlayerColor.YELLOW));
    }

    @Test
    void needsAGameInTheSession() {
        assertThrows(IllegalStateException.class, () -> new GameViewModel(navigator, session));
    }

    @Test
    void leavesTheGameToTheServerSelection() {
        startGame(7, 7);
        GameViewModel viewModel = new GameViewModel(navigator, session);

        viewModel.leave();

        assertEquals(Screen.CONNECTION, navigator.currentScreen());
        assertNull(session.gameSetupProperty().get());
    }
}
