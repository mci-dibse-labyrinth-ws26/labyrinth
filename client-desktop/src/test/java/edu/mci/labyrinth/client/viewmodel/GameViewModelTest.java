package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.viewmodel.GameFixture.ANNA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.JULIA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.GameStateMapper;
import edu.mci.labyrinth.client.model.PlayerInfo;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.client.net.FakeGameServer;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.model.Board;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.MapChangeListener;
import javafx.collections.SetChangeListener;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-305")
class GameViewModelTest {

    private final GameFixture game = new GameFixture();

    @Test
    void showsTheBoardAndSpareTileOfTheServer() {
        game.start();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        GameViewModel viewModel = game.viewModel();

        assertEquals(game.board, viewModel.boardProperty().get());
        assertEquals(game.board.spareTile(), viewModel.spareTileProperty().get());
    }

    @Test
    void showsTheSpareTileOfTheStartBeforeTheFirstState() {
        game.start();

        GameViewModel viewModel = game.viewModel();

        assertNull(viewModel.boardProperty().get());
        assertEquals(GameStateMapper.tile(game.client.gameStartProperty().get().spareTile()),
                viewModel.spareTileProperty().get());
    }

    @Test
    void placesFiguresOnTheirFieldsAndShowsTheStartCorners() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(game.setup.startPositions(), viewModel.figurePositions());
        assertEquals(game.setup.startPositions(), viewModel.homePositions());
    }

    @Test
    void followsEveryNewStateOfTheServer() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        game.push(new Push(1, Direction.DOWN), 0);
        game.positions.put(PlayerColor.RED, new Position(1, 0));
        game.send(JULIA_ID, TurnState.WAITING_FOR_MOVE);

        assertEquals(game.board, viewModel.boardProperty().get());
        assertEquals(new Position(1, 0), viewModel.figurePositions().get(PlayerColor.RED));
    }

    @Test
    void showsThePlayersWithTheirRemainingTreasuresAndBonuses() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        GameStateUpdateMessage.Data state = game.state(ANNA_ID, TurnState.WAITING_FOR_PUSH,
                List.of()).data();
        GamePlayer anna = state.players().get(1);
        GamePlayer annaWithBonus = new GamePlayer(anna.playerId(), anna.username(),
                anna.playerColor(), anna.currentPosition(), anna.homePosition(), 1,
                List.of(edu.mci.labyrinth.protocol.model.BonusType.BEAM), false, false, true);

        game.server.deliver(new GameStateUpdateMessage(new GameStateUpdateMessage.Data(
                state.board(), List.of(state.players().get(0), annaWithBonus),
                state.currentTurnInfo())));

        assertEquals(List.of(new PlayerInfo("Julia", PlayerColor.RED, false, false, true),
                new PlayerInfo("Anna", PlayerColor.BLUE, false, true, false)),
                viewModel.players());
        assertEquals(GameFixture.TREASURES, viewModel.remainingTreasures().get(PlayerColor.RED));
        assertEquals(1, viewModel.remainingTreasures().get(PlayerColor.BLUE));
        assertEquals(List.of(), viewModel.bonusInventory().get(PlayerColor.RED));
        assertEquals(List.of(BonusType.BEAM), viewModel.bonusInventory().get(PlayerColor.BLUE));
    }

    @Test
    void removesTheFigureOfAPlayerWhoHasLeft() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);
        assertTrue(viewModel.figurePositions().containsKey(PlayerColor.BLUE));
        GameStateUpdateMessage.Data state = game.state(JULIA_ID, TurnState.WAITING_FOR_PUSH,
                List.of()).data();
        GamePlayer anna = state.players().get(1);
        GamePlayer annaHasLeft = new GamePlayer(anna.playerId(), anna.username(),
                anna.playerColor(), null, anna.homePosition(), anna.remainingTreasureCount(),
                List.of(), false, true, false);

        game.server.deliver(new GameStateUpdateMessage(new GameStateUpdateMessage.Data(
                state.board(), List.of(state.players().get(0), annaHasLeft),
                state.currentTurnInfo())));

        assertFalse(viewModel.figurePositions().containsKey(PlayerColor.BLUE));
        assertTrue(viewModel.figurePositions().containsKey(PlayerColor.RED));
        assertEquals(new PlayerInfo("Anna", PlayerColor.BLUE, false, false, false),
                viewModel.players().get(1));
        assertEquals(GameViewModel.Phase.PUSH, viewModel.phaseProperty().get());
    }

    @Test
    void showsAChangedConnectionBeforeTheNextState() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        game.server.deliver(new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data(ANNA_ID, null, false)));

        assertEquals(new PlayerInfo("Anna", PlayerColor.BLUE, false, false, false),
                viewModel.players().get(1));

        game.server.deliver(new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data(ANNA_ID, true, null)));

        assertEquals(new PlayerInfo("Anna", PlayerColor.BLUE, false, true, false),
                viewModel.players().get(1));
        assertEquals(new PlayerInfo("Julia", PlayerColor.RED, false, false, true),
                viewModel.players().get(0));
    }

    @Test
    void ignoresAnUpdateOfAnUnknownPlayer() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        List<PlayerInfo> before = List.copyOf(viewModel.players());

        game.server.deliver(new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data("nobody", true, false)));

        assertEquals(before, viewModel.players());
    }

    @Test
    void keepsNotifyingListenersOfItsReadOnlyViews() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        List<Object> changes = new ArrayList<>();
        viewModel.remainingTreasures().addListener(
                (MapChangeListener<PlayerColor, Integer>) changes::add);
        viewModel.reachablePositions().addListener(
                (SetChangeListener<Position>) changes::add);
        System.gc();

        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(new Push(1, Direction.RIGHT));

        assertSame(viewModel.figurePositions(), viewModel.figurePositions());
        assertTrue(changes.size() >= 2, changes.toString());
    }

    @Test
    void removesTheFigureOfAPlayerWhoLeft() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        GameStateUpdateMessage.Data state = game.state(JULIA_ID, TurnState.WAITING_FOR_PUSH,
                List.of()).data();

        game.server.deliver(new GameStateUpdateMessage(new GameStateUpdateMessage.Data(
                state.board(), List.of(state.players().get(0)), state.currentTurnInfo())));

        assertEquals(1, viewModel.players().size());
        assertFalse(viewModel.figurePositions().containsKey(PlayerColor.BLUE));
        assertFalse(viewModel.remainingTreasures().containsKey(PlayerColor.BLUE));
    }

    @Test
    @Tag("F-308")
    void namesThePlayerWhoseTurnItIs() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        game.send(ANNA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(PlayerColor.BLUE, viewModel.currentPlayerProperty().get());
        assertEquals(PlayerColor.RED, viewModel.ownColorProperty().get());
        assertEquals("Anna ist am Zug.", last(viewModel.events()));

        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);
        assertEquals("Anna ist am Zug.", last(viewModel.events()));

        game.clock.advance(Duration.ofSeconds(5));
        game.nextTurn(JULIA_ID);

        assertEquals(PlayerColor.RED, viewModel.currentPlayerProperty().get());
        assertEquals("Du bist am Zug.", last(viewModel.events()));
    }

    @Test
    void startsTheEventsWithTheBoardSize() {
        game.start();

        GameViewModel viewModel = game.viewModel();

        assertEquals("Die Partie hat begonnen: 7 × 7 Felder.", viewModel.events().get(0));
    }

    @Test
    @Tag("NF-06")
    void showsTheOwnTargetWithTheNameOfTheCore() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        assertNull(viewModel.ownTargetProperty().get());
        assertEquals(GameViewModel.UNKNOWN_TARGET_TEXT, viewModel.ownTargetTextProperty().get());

        game.server.sendNextTreasure(1, 3);

        assertEquals(Treasure.of(1), viewModel.ownTargetProperty().get());
        assertEquals("Krone", viewModel.ownTargetTextProperty().get());
    }

    @Test
    void showsATargetThatArrivedBeforeTheView() {
        game.start();
        game.server.sendNextTreasure(5, 3);

        GameViewModel viewModel = game.viewModel();

        assertEquals(Treasure.of(5), viewModel.ownTargetProperty().get());
        assertEquals("Schwert", viewModel.ownTargetTextProperty().get());
    }

    @Test
    void sendsThePlayerHomeAfterTheLastTreasure() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.server.sendNextTreasure(5, 1);

        game.server.sendNextTreasure(null, 0);

        assertNull(viewModel.ownTargetProperty().get());
        assertEquals(GameViewModel.HOME_TARGET_TEXT, viewModel.ownTargetTextProperty().get());
    }

    @Test
    void showsAFallbackForAnUnknownTreasure() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        game.server.sendNextTreasure(30, 1);

        assertNull(viewModel.ownTargetProperty().get());
        assertEquals(GameViewModel.UNKNOWN_TARGET_TEXT, viewModel.ownTargetTextProperty().get());
    }

    @Test
    @Tag("M-10")
    void countsDownTheTurnTime() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(30, viewModel.turnSecondsLeftProperty().get());
        assertEquals("0:30", viewModel.turnTimeTextProperty().get());

        game.clock.advance(Duration.ofMillis(12_500));
        viewModel.refreshTimes();
        assertEquals("0:18", viewModel.turnTimeTextProperty().get());

        game.clock.advance(Duration.ofSeconds(40));
        viewModel.refreshTimes();
        assertEquals("0:00", viewModel.turnTimeTextProperty().get());
    }

    @Test
    @Tag("F-223")
    void countsDownTheGameTime() {
        game.start();
        GameViewModel viewModel = game.viewModel();

        assertFalse(viewModel.unlimitedGameProperty().get());
        assertEquals("30:00", viewModel.gameTimeTextProperty().get());

        game.clock.advance(Duration.ofMinutes(29).plusSeconds(30));
        viewModel.refreshTimes();
        assertEquals(30, viewModel.gameSecondsLeftProperty().get());

        game.clock.advance(Duration.ofMinutes(5));
        viewModel.refreshTimes();
        assertEquals("0:00", viewModel.gameTimeTextProperty().get());
    }

    @Test
    @Tag("F-223")
    void correctsTheTimesByTheClockOfTheServer() {
        // The own clock is 20 seconds behind the server.
        game.clock.advance(Duration.ofSeconds(-20));
        game.start();
        GameViewModel viewModel = game.viewModel();

        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        assertEquals(Duration.ofSeconds(20), game.client.serverClockOffset());
        assertEquals("0:30", viewModel.turnTimeTextProperty().get());
        assertEquals("30:00", viewModel.gameTimeTextProperty().get());
    }

    @Test
    @Tag("F-223")
    void showsTheGameOfOurServerWithoutTimeLimitAsUnlimited() {
        game.start("9999-12-31T23:59:59Z");

        GameViewModel viewModel = game.viewModel();

        assertTrue(viewModel.unlimitedGameProperty().get());
        assertEquals(GameViewModel.UNLIMITED_TEXT, viewModel.gameTimeTextProperty().get());
    }

    @Test
    @Tag("F-223")
    void showsTheStandardGameWithoutTimeLimitAsUnlimited() {
        // Standard 4.0.0: start plus 24 hours, arriving a few seconds late.
        game.start(START.plus(Duration.ofHours(24)).minusSeconds(5).toString());

        GameViewModel viewModel = game.viewModel();
        game.clock.advance(Duration.ofHours(2));
        viewModel.refreshTimes();

        assertEquals(GameViewModel.UNLIMITED_TEXT, viewModel.gameTimeTextProperty().get());
    }

    @Test
    @Tag("F-223")
    void showsAnUnreadableGameEndAsUnlimited() {
        game.start("tomorrow");

        assertEquals(GameViewModel.UNLIMITED_TEXT,
                game.viewModel().gameTimeTextProperty().get());
    }

    @Test
    void computesWholeSecondsRoundedUp() {
        Instant now = Instant.parse("2026-12-14T10:00:00Z");

        assertEquals(1800, GameViewModel.secondsBetween(now, now.plusSeconds(1800)));
        assertEquals(1, GameViewModel.secondsBetween(now, now.plusMillis(1)));
        assertEquals(0, GameViewModel.secondsBetween(now, now));
        assertEquals(0, GameViewModel.secondsBetween(now, now.minusSeconds(3)));
    }

    @Test
    @Tag("F-308")
    void keepsTheLastStateIfANewOneCannotBeDrawn() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        GameStateUpdateMessage.Data state = game.state(ANNA_ID, TurnState.WAITING_FOR_PUSH,
                List.of()).data();
        Board broken = new Board(7, 7, state.board().tiles().subList(0, 6),
                state.board().spareTile(), null);

        game.server.deliver(new GameStateUpdateMessage(new GameStateUpdateMessage.Data(broken,
                state.players(), state.currentTurnInfo())));

        assertEquals(game.board, viewModel.boardProperty().get());
        assertEquals(PlayerColor.RED, viewModel.currentPlayerProperty().get());
        assertEquals(GameViewModel.UNREADABLE_STATE_TEXT, last(viewModel.events()));
    }

    @Test
    void needsAStartedGame() {
        FakeGameServer server = new FakeGameServer();

        assertThrows(IllegalStateException.class, () -> new GameViewModel(
                new Navigator(Screen.GAME), new ClientSession(), server.newClient(),
                game.clock));
    }

    @Test
    void leavesTheGameWithDisconnect() {
        game.start();
        game.session.ownColorProperty().set(PlayerColor.RED);
        GameViewModel viewModel = game.viewModel();

        viewModel.leave();

        assertInstanceOf(DisconnectMessage.class, game.server.lastSent());
        assertTrue(game.server.isClosed());
        assertEquals(Screen.CONNECTION, game.navigator.currentScreen());
        assertFalse(game.navigator.canGoBackProperty().get());
        assertNull(game.session.ownColorProperty().get());
    }

    @Test
    @Tag("F-308")
    void endsTheInputWhenTheConnectionIsLost() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);
        viewModel.selectInsertion(new Push(1, Direction.RIGHT));
        assertTrue(viewModel.connectedProperty().get());

        game.server.closeByServer();

        assertFalse(viewModel.connectedProperty().get());
        assertEquals(GameViewModel.Phase.WAITING, viewModel.phaseProperty().get());
        assertNull(viewModel.selectedPushProperty().get());
        assertFalse(viewModel.canRotateProperty().get());
        assertEquals(game.board, viewModel.boardProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, viewModel.errorMessageProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, viewModel.statusTextProperty().get());
        assertEquals(ErrorTexts.CONNECTION_LOST, last(viewModel.events()));

        viewModel.leave();
        assertEquals(Screen.CONNECTION, game.navigator.currentScreen());
    }

    @Test
    void stopsReactingAfterDispose() {
        game.start();
        GameViewModel viewModel = game.viewModel();
        game.send(JULIA_ID, TurnState.WAITING_FOR_PUSH);

        viewModel.dispose();
        game.send(ANNA_ID, TurnState.WAITING_FOR_PUSH);
        game.server.closeByServer();

        assertEquals(PlayerColor.RED, viewModel.currentPlayerProperty().get());
        assertTrue(viewModel.connectedProperty().get());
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
    void offersTheInsertionPointsOfTheBoardOfTheServer() {
        game.start();

        assertEquals(GameViewModel.insertionPoints(7, 7), game.viewModel().insertionPoints());
    }

    @Test
    void namesEveryColorInGerman() {
        assertEquals("Rot", GameViewModel.colorName(PlayerColor.RED));
        assertEquals("Blau", GameViewModel.colorName(PlayerColor.BLUE));
        assertEquals("Grün", GameViewModel.colorName(PlayerColor.GREEN));
        assertEquals("Gelb", GameViewModel.colorName(PlayerColor.YELLOW));
    }

    private static String last(List<String> events) {
        return events.get(events.size() - 1);
    }
}
