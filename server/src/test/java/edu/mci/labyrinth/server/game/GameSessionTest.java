package edu.mci.labyrinth.server.game;

import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Tile;
import edu.mci.labyrinth.core.TileShape;
import edu.mci.labyrinth.core.Treasure;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.MoveFigureMessage;
import edu.mci.labyrinth.protocol.message.command.PassMoveMessage;
import edu.mci.labyrinth.protocol.message.command.PushTileMessage;
import edu.mci.labyrinth.protocol.message.event.GameOverMessage;
import edu.mci.labyrinth.protocol.message.event.GameStartedMessage;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.NextTreasureMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerDisconnectedMessage;
import edu.mci.labyrinth.protocol.message.event.TimeoutWarningMessage;
import edu.mci.labyrinth.protocol.message.event.TreasureFoundMessage;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.Direction;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import edu.mci.labyrinth.protocol.model.GameOverReason;
import edu.mci.labyrinth.protocol.model.PlayerDisconnectedReason;
import edu.mci.labyrinth.protocol.model.Push;
import edu.mci.labyrinth.protocol.model.TurnState;
import edu.mci.labyrinth.server.ManualScheduler;
import edu.mci.labyrinth.server.TestClock;
import edu.mci.labyrinth.server.lobby.GameStartSettings;
import edu.mci.labyrinth.server.lobby.LobbyMember;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GameSessionTest {

    private static final PassMoveMessage PASS = new PassMoveMessage(new PassMoveMessage.Data());
    private static final PushTileMessage PUSH = new PushTileMessage(new Push(1, 0, 1, Direction.RIGHT));
    private final TestClock clock = new TestClock();
    private final ManualScheduler scheduler = new ManualScheduler();
    private final List<Delivery> events = new ArrayList<>();
    private GameSession session;

    @BeforeEach
    void start() {
        Treasure red = Treasure.of(0);
        Treasure blue = Treasure.of(1);
        Tile horizontal = new Tile(TileShape.STRAIGHT, 1, false, null, null);
        Tile[][] tiles = {
            {new Tile(TileShape.CORNER, 1, true, null, null),
                new Tile(TileShape.STRAIGHT, 1, false, red, null),
                new Tile(TileShape.CORNER, 2, true, null, null)},
            {horizontal, horizontal, horizontal},
            {new Tile(TileShape.CORNER, 0, true, null, null),
                new Tile(TileShape.STRAIGHT, 1, false, blue, null),
                new Tile(TileShape.CORNER, 3, true, null, null)}
        };
        List<PlayerColor> order = List.of(PlayerColor.RED, PlayerColor.BLUE);
        GameSetup setup = new GameSetup(new Board(3, 3, tiles, horizontal), order,
            Map.of(PlayerColor.RED, new Position(0, 0), PlayerColor.BLUE, new Position(2, 2)),
            Map.of(PlayerColor.RED, List.of(red), PlayerColor.BLUE, List.of(blue)), order);
        session = new GameSession(setup,
            List.of(new LobbyMember("red", "Red", PlayerColor.RED, "r-token"),
                new LobbyMember("blue", "Blue", PlayerColor.BLUE, "b-token")),
            new GameStartSettings(3, 3, 2, 1, 300, 0), clock, scheduler,
            (recipient, message) -> events.add(new Delivery(recipient, message)));
        session.start();
    }

    @AfterEach
    void close() {
        session.close();
    }

    @Test
    @Tag("F-210")
    @Tag("NF-06")
    void sendsInitialStateAndPrivateTreasures() {
        assertInstanceOf(GameStartedMessage.class, events.get(0).message());
        assertInstanceOf(GameStateUpdateMessage.class, events.get(1).message());
        assertNull(events.get(0).recipient());
        assertNull(events.get(1).recipient());
        assertEquals("red", events.get(2).recipient());
        assertEquals("blue", events.get(3).recipient());
        assertEquals(0, assertInstanceOf(NextTreasureMessage.class, events.get(2).message()).data().treasureId());
        assertEquals(1, assertInstanceOf(NextTreasureMessage.class, events.get(3).message()).data().treasureId());
        assertEquals(4, events.size());
    }

    @Test
    @Tag("V-02")
    @Tag("V-03")
    @Tag("V-04")
    @Tag("F-212")
    @Tag("A-54")
    void rejectsWithoutChangingStateAndAllowsRetry() throws GameCommandRejectedException {
        rejected("unknown", PUSH, ErrorCode.PLAYER_NOT_CONNECTED);
        rejected("blue", PUSH, ErrorCode.NOT_YOUR_TURN);
        rejected("red", PASS, ErrorCode.INVALID_TURN_PHASE);
        rejected("red", new PushTileMessage(new Push(0, 0, 0, Direction.RIGHT)), ErrorCode.INVALID_PUSH);
        session.handle("red", PUSH);
        rejected("red", PUSH, ErrorCode.INVALID_TURN_PHASE);
        rejected("red", move(0, 1), ErrorCode.INVALID_TURN_PHASE);
        session.handle("red", PASS);
        rejected("red", move(-1, 0), ErrorCode.TARGET_UNREACHABLE);
        session.handle("red", PASS);
        assertEquals("blue", session.snapshot().data().currentTurnInfo().activePlayerId());
    }

    @Test
    @Tag("F-211")
    @Tag("F-216")
    void followsThreePhasesWithoutExtendingDeadline() throws GameCommandRejectedException {
        var deadline = session.snapshot().data().currentTurnInfo().turnEndTime();
        assertNull(session.snapshot().data().currentTurnInfo().activeBonus());
        assertEquals(1, session.snapshot().data().currentTurnInfo().remainingPushes());
        clock.advance(Duration.ofSeconds(2));
        session.handle("red", PUSH);
        assertEquals(0, session.snapshot().data().currentTurnInfo().remainingPushes());
        assertEquals(TurnState.WAITING_FOR_BONUS_USE, phase());
        assertTrue(session.snapshot().data().currentTurnInfo().reachablePositions().isEmpty());
        session.handle("red", PASS);
        assertEquals(TurnState.WAITING_FOR_MOVE, phase());
        assertTrue(session.snapshot().data().currentTurnInfo().reachablePositions().contains(new Coordinates(0, 1)));
        assertEquals(deadline, session.snapshot().data().currentTurnInfo().turnEndTime());
        session.handle("red", PASS);
        assertEquals(TurnState.WAITING_FOR_PUSH, phase());
        assertEquals("blue", session.snapshot().data().currentTurnInfo().activePlayerId());
        assertEquals(clock.instant().plusSeconds(30).toString(), session.snapshot().data().currentTurnInfo().turnEndTime());
    }

    @Test
    @Tag("A-10")
    void passingMoveKeepsPositionAndCountsNoSteps() throws GameCommandRejectedException {
        session.handle("red", PUSH);
        session.handle("red", PASS);
        var before = session.snapshot().data().players().getFirst().currentPosition();

        session.handle("red", PASS);

        assertEquals(before, session.snapshot().data().players().getFirst().currentPosition());
        assertEquals("blue", session.snapshot().data().currentTurnInfo().activePlayerId());
        session.leave("blue");
        var over = assertInstanceOf(GameOverMessage.class, events.getLast().message());
        assertEquals("red", over.data().ranking().getFirst().playerId());
        assertEquals(0, over.data().ranking().getFirst().stats().stepsTaken());
    }

    @Test
    @Tag("F-213")
    @Tag("A-13")
    @Tag("A-14")
    @Tag("A-53")
    void collectsTreasureAndWinsOnlyAfterReturningHome() throws GameCommandRejectedException {
        session.handle("red", PUSH);
        session.handle("red", PASS);
        session.handle("red", move(0, 1));
        var found = events.stream().filter(e -> e.message() instanceof TreasureFoundMessage).findFirst().orElseThrow();
        assertNull(found.recipient());
        var home = events.stream().filter(e -> e.message() instanceof NextTreasureMessage next
            && next.data().treasureId() == null).findFirst().orElseThrow();
        assertEquals("red", home.recipient());
        assertEquals(0, assertInstanceOf(NextTreasureMessage.class, home.message()).data().remainingTreasureCount());
        assertNull(session.snapshot().data().board().tiles().get(0).get(1).treasure());
        assertTrue(events.stream().noneMatch(e -> e.message() instanceof GameOverMessage));
        session.handle("blue", PUSH);
        session.handle("blue", PASS);
        session.handle("blue", PASS);
        session.handle("red", PUSH);
        session.handle("red", PASS);
        session.handle("red", move(0, 0));
        var over = assertInstanceOf(GameOverMessage.class, events.getLast().message());
        assertEquals(GameOverReason.HOME_REACHED_ALL_TREASURES, over.data().reason());
        assertEquals("red", over.data().winnerPlayerId());
        var stats = over.data().ranking().getFirst().stats();
        assertEquals(2, stats.stepsTaken());
        assertEquals(2, stats.tilesPushed());
        assertEquals(1, stats.treasuresCollected());
    }

    @Test
    @Tag("A-22")
    @Tag("V-02")
    void timeoutWarnsThenRemovesPlayer() {
        advance(30);
        assertInstanceOf(TimeoutWarningMessage.class, events.getLast().message());
        rejected("red", PUSH, ErrorCode.PLAYER_NOT_CONNECTED);
        advance(3);
        assertInstanceOf(PlayerDisconnectedMessage.class, events.get(events.size() - 2).message());
        var over = assertInstanceOf(GameOverMessage.class, events.getLast().message());
        assertEquals("blue", over.data().winnerPlayerId());
        assertEquals(GameOverReason.TOO_FEW_PLAYERS, over.data().reason());
        assertTrue(over.data().ranking().get(0).isConnected());
        assertFalse(over.data().ranking().get(0).hasLeft());
        assertFalse(over.data().ranking().get(1).isConnected());
        assertTrue(over.data().ranking().get(1).hasLeft());
        rejected("red", PUSH, ErrorCode.PLAYER_NOT_CONNECTED);
    }

    @Test
    @Tag("A-22")
    void protocolViolationUsesWarningCountdown() {
        session.protocolViolation("blue");
        assertInstanceOf(TimeoutWarningMessage.class, events.getLast().message());
        advance(3);
        var removal = assertInstanceOf(PlayerDisconnectedMessage.class, events.get(events.size() - 2).message());
        assertEquals(PlayerDisconnectedReason.PROTOCOL_VIOLATION, removal.data().reason());
        assertEquals("red", assertInstanceOf(GameOverMessage.class, events.getLast().message()).data().winnerPlayerId());
    }

    private void rejected(String player, Message command, ErrorCode expected) {
        var before = session.snapshot();
        int eventCount = events.size();
        var exception = assertThrows(GameCommandRejectedException.class, () -> session.handle(player, command));
        assertEquals(expected, exception.errorCode());
        assertEquals(before, session.snapshot());
        assertEquals(eventCount, events.size());
    }

    private TurnState phase() {
        return session.snapshot().data().currentTurnInfo().turnState();
    }

    private static MoveFigureMessage move(int row, int column) {
        return new MoveFigureMessage(new MoveFigureMessage.Data(new Coordinates(row, column)));
    }

    private void advance(long seconds) {
        var duration = Duration.ofSeconds(seconds);
        clock.advance(duration);
        scheduler.advance(duration);
    }

    private record Delivery(String recipient, Message message) {
    }
}
