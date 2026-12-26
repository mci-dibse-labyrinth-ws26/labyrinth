package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.viewmodel.GameFixture.ANNA_ID;
import static edu.mci.labyrinth.client.viewmodel.GameFixture.JULIA_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.client.net.GameMessages;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.message.event.AchievementUnlockedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusCollectedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusSpawnedMessage;
import edu.mci.labyrinth.protocol.message.event.BonusUsedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.message.event.TimeoutWarningMessage;
import edu.mci.labyrinth.protocol.message.event.TreasureFoundMessage;
import edu.mci.labyrinth.protocol.model.BonusType;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-308")
class GameViewModelEventsTest {

    private final GameFixture game = new GameFixture();
    private GameViewModel viewModel;

    @BeforeEach
    void startTheGame() {
        game.start();
        game.positions.put(PlayerColor.BLUE, new Position(1, 2));
        viewModel = game.viewModel();
        game.send(ANNA_ID, TurnState.WAITING_FOR_PUSH);
    }

    /** Returns the first field of the board with a treasure. */
    private Position treasureField() {
        for (int row = 0; row < game.board.rows(); row++) {
            for (int col = 0; col < game.board.cols(); col++) {
                if (game.board.tileAt(new Position(row, col)).treasure() != null) {
                    return new Position(row, col);
                }
            }
        }
        throw new IllegalStateException("No treasure on the board");
    }

    private String last() {
        return viewModel.events().get(viewModel.events().size() - 1);
    }

    @Test
    void namesThePushOfAPlayer() {
        game.push(new Push(3, Direction.RIGHT), 0);
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);

        assertEquals("Anna schiebt den Gang in Zeile 3 von links ein.", last());
    }

    @Test
    void namesThePushBeforeTheBonusPhase() {
        game.push(new Push(1, Direction.UP), 0);
        game.send(ANNA_ID, TurnState.WAITING_FOR_BONUS_USE);
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);

        assertEquals("Anna schiebt den Gang in Spalte 1 von unten ein.", last());
        assertEquals(1, viewModel.events().stream().filter(text -> text.contains("schiebt"))
                .count());
    }

    @Test
    void namesTheFieldAPlayerMovedTo() {
        game.push(new Push(3, Direction.RIGHT), 0);
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);

        game.positions.put(PlayerColor.BLUE, new Position(2, 2));
        game.clock.advance(Duration.ofSeconds(4));
        game.nextTurn(JULIA_ID);

        List<String> events = viewModel.events();
        assertEquals("Anna zieht auf Zeile 2, Spalte 2.", events.get(events.size() - 2));
        assertEquals("Du bist am Zug.", last());
    }

    @Test
    void namesAPlayerWhoStayed() {
        game.push(new Push(3, Direction.RIGHT), 0);
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);

        game.clock.advance(Duration.ofSeconds(4));
        game.nextTurn(JULIA_ID);

        List<String> events = viewModel.events();
        assertEquals("Anna bleibt stehen.", events.get(events.size() - 2));
    }

    @Test
    void speaksToTheOwnPlayerAboutOwnActions() {
        game.clock.advance(Duration.ofSeconds(4));
        game.nextTurn(JULIA_ID);

        game.push(new Push(5, Direction.DOWN), 2);
        game.send(JULIA_ID, TurnState.WAITING_FOR_MOVE);

        assertEquals("Du schiebst den Gang in Spalte 5 von oben ein.", last());
    }

    @Test
    void reportsFoundTreasuresAndTheNextOwnTarget() {
        game.server.deliver(new TreasureFoundMessage(new TreasureFoundMessage.Data(ANNA_ID, 4, 10)));
        assertEquals("Anna hat einen Schatz gefunden: Kelch.", last());

        game.server.sendNextTreasure(7, 2);
        assertEquals("Dein nächstes Ziel: Buch.", last());

        game.server.sendNextTreasure(null, 0);
        assertEquals("Alle Schätze gefunden. Zurück zu deiner Startecke!", last());
    }

    @Test
    void reportsAFoundTreasureWithAnUnknownIdentifier() {
        game.server.deliver(new TreasureFoundMessage(new TreasureFoundMessage.Data(ANNA_ID, 30, 10)));

        assertEquals("Anna hat einen Schatz gefunden: unbekannt.", last());
    }

    @Test
    void namesTheMoveBeforeTheTreasureFoundWithIt() {
        game.push(new Push(3, Direction.RIGHT), 0);
        game.send(ANNA_ID, TurnState.WAITING_FOR_MOVE);
        Position field = treasureField();
        Treasure treasure = game.board.tileAt(field).treasure();

        game.server.deliver(new TreasureFoundMessage(new TreasureFoundMessage.Data(ANNA_ID,
                treasure.id(), 10)));
        game.positions.put(PlayerColor.BLUE, field);
        game.clock.advance(Duration.ofSeconds(4));
        game.nextTurn(JULIA_ID);

        List<String> events = viewModel.events();
        assertEquals(List.of(GameEventTexts.moved("Anna", false, field),
                "Anna hat einen Schatz gefunden: " + treasure.name() + ".", "Du bist am Zug."),
                events.subList(events.size() - 3, events.size()));
    }

    @Test
    void reportsTimeoutsDepartedPlayersAndConnections() {
        game.server.deliver(new TimeoutWarningMessage(
                new TimeoutWarningMessage.Data(ANNA_ID, 3)));
        assertEquals("Anna reagiert nicht und wird in 3 s entfernt.", last());

        game.server.deliver(new PlayerUpdatedMessage(
                new PlayerUpdatedMessage.Data(ANNA_ID, true, false)));
        List<String> events = viewModel.events();
        assertEquals("Anna hat die Verbindung verloren.", events.get(events.size() - 2));
        assertEquals("Anna lässt jetzt die KI spielen.", last());

        game.server.deliver(new PlayerDisconnectedMessage(
                new PlayerDisconnectedMessage.Data(ANNA_ID, PlayerDisconnectedReason.TIMEOUT)));
        assertEquals("Anna wurde wegen Zeitüberschreitung entfernt.", last());
    }

    @Test
    void reportsBonusesAndAchievements() {
        game.server.deliver(new BonusSpawnedMessage(new BonusSpawnedMessage.Data("b1",
                BonusType.SWAP, GameMessages.at(3, 3))));
        assertEquals("Ein Bonus ist erschienen: Tauschen.", last());

        game.server.deliver(new BonusCollectedMessage(new BonusCollectedMessage.Data(ANNA_ID,
                "b1", BonusType.SWAP)));
        assertEquals("Anna sammelt den Bonus Tauschen ein.", last());

        game.server.deliver(new BonusUsedMessage(new BonusUsedMessage.BeamData(JULIA_ID,
                new BonusUsedMessage.BeamDetails(GameMessages.at(2, 2)))));
        assertEquals("Du setzt den Bonus Beamen ein.", last());

        game.server.deliver(new AchievementUnlockedMessage(new AchievementUnlockedMessage.Data(
                ANNA_ID, "SCHNELLSTARTER", "Erster Schatz", 3)));
        assertEquals("Anna erhält das Achievement „SCHNELLSTARTER“ (+3 Punkte).", last());
    }

    @Test
    void showsARejectedCommandUntilTheNextPhase() {
        game.clock.advance(Duration.ofSeconds(4));
        game.nextTurn(JULIA_ID);
        viewModel.selectInsertion(new Push(1, Direction.RIGHT));
        viewModel.confirmPush();

        game.server.sendError(ErrorCode.INVALID_PUSH, "PUSH_TILE");

        assertEquals(ErrorTexts.forCode(ErrorCode.INVALID_PUSH),
                viewModel.errorMessageProperty().get());
        assertEquals(GameEventTexts.rejected(ErrorCode.INVALID_PUSH), last());

        viewModel.confirmPush();
        assertEquals("", viewModel.errorMessageProperty().get());

        game.server.sendError(ErrorCode.INVALID_PUSH, "PUSH_TILE");
        game.push(new Push(1, Direction.RIGHT), 0);
        game.send(JULIA_ID, TurnState.WAITING_FOR_MOVE);
        assertEquals("", viewModel.errorMessageProperty().get());
    }

    @Test
    void keepsTheEventListShort() {
        for (int i = 0; i < GameViewModel.MAX_EVENTS + 20; i++) {
            game.server.deliver(new TimeoutWarningMessage(
                    new TimeoutWarningMessage.Data(ANNA_ID, i)));
        }

        assertEquals(GameViewModel.MAX_EVENTS, viewModel.events().size());
        assertTrue(last().contains(String.valueOf(GameViewModel.MAX_EVENTS + 19)));
    }
}
