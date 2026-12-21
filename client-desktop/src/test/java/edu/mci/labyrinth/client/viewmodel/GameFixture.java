package edu.mci.labyrinth.client.viewmodel;

import static edu.mci.labyrinth.client.net.FakeGameServer.player;

import edu.mci.labyrinth.client.model.ClientSession;
import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.client.navigation.Navigator;
import edu.mci.labyrinth.client.navigation.Screen;
import edu.mci.labyrinth.client.net.FakeGameServer;
import edu.mci.labyrinth.client.net.GameMessages;
import edu.mci.labyrinth.client.net.GameServerClient;
import edu.mci.labyrinth.core.Board;
import edu.mci.labyrinth.core.BoardGenerator;
import edu.mci.labyrinth.core.GameConfig;
import edu.mci.labyrinth.core.GameSetup;
import edu.mci.labyrinth.core.PlayerColor;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.core.PushResult;
import edu.mci.labyrinth.core.TilePusher;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.model.Coordinates;
import edu.mci.labyrinth.protocol.model.GamePlayer;
import edu.mci.labyrinth.protocol.model.LobbyPlayer;
import edu.mci.labyrinth.protocol.model.TurnState;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A running two-player game for tests of the game view model: Julia (red, own player) against
 * Anna (blue), on a 7 x 7 board from the core with a fixed seed.
 *
 * <p>The fixture plays the server: it keeps board and figures, applies pushes with the core and
 * sends complete game states through a {@link FakeGameServer}.
 */
final class GameFixture {

    static final ServerEntry SERVER = ServerEntry.direct("localhost", 9000);
    static final String JULIA_ID = "p1";
    static final String ANNA_ID = "p2";
    static final Instant START = Instant.parse("2026-12-14T10:00:00Z");
    static final int TREASURES = 3;

    final FakeGameServer server = new FakeGameServer();
    final MutableClock clock = new MutableClock(START);
    final GameServerClient client = server.newClient(clock);
    final Navigator navigator = new Navigator(Screen.CONNECTION);
    final ClientSession session = new ClientSession();
    final GameSetup setup = BoardGenerator.generate(new GameConfig(7, 7, 2, TREASURES),
            List.of(PlayerColor.RED, PlayerColor.BLUE), 39L);

    Board board = setup.board();
    final Map<PlayerColor, Position> positions = new EnumMap<>(setup.startPositions());
    final Map<PlayerColor, Integer> remaining = new EnumMap<>(Map.of(
            PlayerColor.RED, TREASURES, PlayerColor.BLUE, TREASURES));
    edu.mci.labyrinth.protocol.model.Push lastPush;
    Instant turnEnd = START.plusSeconds(30);

    /** Logs in as Julia, lets Anna join and starts the game with the given end time. */
    GameFixture start(String gameEndTime) {
        LobbyPlayer julia = player(JULIA_ID, "Julia",
                edu.mci.labyrinth.protocol.model.PlayerColor.RED, true);
        LobbyPlayer anna = player(ANNA_ID, "Anna",
                edu.mci.labyrinth.protocol.model.PlayerColor.BLUE, false);
        client.connect(SERVER, "Julia");
        server.sendServerInfo(START.toString());
        server.acceptLogin(JULIA_ID, "Julia", edu.mci.labyrinth.protocol.model.PlayerColor.RED,
                true);
        server.sendLobby(true, julia, anna);
        server.startGame(board.rows(), board.cols(), gameEndTime);
        navigator.goTo(Screen.GAME);
        return this;
    }

    /** Starts a game of 30 minutes. */
    GameFixture start() {
        return start(START.plus(Duration.ofMinutes(30)).toString());
    }

    GameViewModel viewModel() {
        return new GameViewModel(navigator, session, client, clock);
    }

    Position position(PlayerColor color) {
        return positions.get(color);
    }

    List<GamePlayer> players() {
        return List.of(
                GameMessages.player(JULIA_ID, "Julia",
                        edu.mci.labyrinth.protocol.model.PlayerColor.RED,
                        GameMessages.at(positions.get(PlayerColor.RED)),
                        GameMessages.at(setup.startPositions().get(PlayerColor.RED)),
                        remaining.get(PlayerColor.RED)),
                GameMessages.player(ANNA_ID, "Anna",
                        edu.mci.labyrinth.protocol.model.PlayerColor.BLUE,
                        GameMessages.at(positions.get(PlayerColor.BLUE)),
                        GameMessages.at(setup.startPositions().get(PlayerColor.BLUE)),
                        remaining.get(PlayerColor.BLUE)));
    }

    GameStateUpdateMessage state(String activePlayerId, TurnState phase,
            List<Coordinates> reachable) {
        return GameMessages.state(GameMessages.board(board, lastPush), players(), activePlayerId,
                phase, turnEnd.toString(), reachable);
    }

    /** Sends the complete state with the given player and phase and no reachable fields. */
    void send(String activePlayerId, TurnState phase) {
        server.deliver(state(activePlayerId, phase, List.of()));
    }

    /** Applies a push with the core like the server would, without sending a state. */
    void push(Push push, int rotation) {
        PushResult result = TilePusher.pushWithPlayers(board, positions, push, rotation,
                lastPush == null ? null : edu.mci.labyrinth.client.model.GameStateMapper.push(
                        lastPush));
        board = result.board();
        positions.putAll(result.playerPositions());
        lastPush = edu.mci.labyrinth.client.model.GameStateMapper.command(push, rotation,
                board.rows(), board.cols());
    }

    /** Starts the next turn for a player, 30 seconds from the current time. */
    void nextTurn(String activePlayerId) {
        turnEnd = clock.instant().plusSeconds(30);
        send(activePlayerId, TurnState.WAITING_FOR_PUSH);
    }

    /** An own clock the test can move forward. */
    static final class MutableClock implements InstantSource {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
