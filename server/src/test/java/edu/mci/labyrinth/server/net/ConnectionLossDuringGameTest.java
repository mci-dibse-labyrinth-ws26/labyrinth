package edu.mci.labyrinth.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.event.GameStateUpdateMessage;
import edu.mci.labyrinth.protocol.message.event.PlayerUpdatedMessage;
import edu.mci.labyrinth.protocol.model.TurnState;
import edu.mci.labyrinth.server.ManualScheduler;
import edu.mci.labyrinth.server.TestClock;
import edu.mci.labyrinth.server.lobby.Lobby;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Checks that a lost connection never blocks the game of the others (NF-04). Regression test for
 * AIP6-78: the game worker and the handler waited for each other forever.
 *
 * <p>The timeout needs its own thread, because a blocked thread cannot be interrupted while it
 * waits for a monitor.
 */
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ConnectionLossDuringGameTest {

    private static final String PUSH = "{\"type\":\"PUSH_TILE\",\"data\":"
            + "{\"rowIndex\":1,\"columnIndex\":0,\"rotation\":0,\"direction\":\"RIGHT\"}}";

    private final ManualScheduler scheduler = new ManualScheduler();
    private final Lobby lobby = new Lobby(3);
    private final ConnectionHandler handler = new ConnectionHandler(lobby, new MessageCodec(),
            new TestClock(), scheduler, "test");

    @Test
    @Tag("NF-04")
    @Tag("F-220")
    void gameContinuesIfPlayerIsGoneWhileAnotherPushes() {
        LossyConnection anna = login("a", "Anna");
        LossyConnection ben = login("b", "Ben");
        assertTrue(handler.startGameFromServer());
        boolean annaIsActive = lastState(anna).data().currentTurnInfo().activePlayerId()
                .equals(playerId("Anna"));
        LossyConnection active = annaIsActive ? anna : ben;
        LossyConnection lost = annaIsActive ? ben : anna;

        lost.lose();
        handler.onMessage(active, PUSH);
        scheduler.advance(Duration.ZERO);

        assertEquals(TurnState.WAITING_FOR_BONUS_USE,
                lastState(active).data().currentTurnInfo().turnState());
        assertEquals(List.of(playerId(annaIsActive ? "Ben" : "Anna")), reportedAsLost(active));
        handler.shutdown();
    }

    @Test
    @Tag("NF-04")
    @Tag("F-220")
    void reportsBothPlayersIfTwoAreLostAtTheSameTime() {
        LossyConnection anna = login("a", "Anna");
        LossyConnection ben = login("b", "Ben");
        LossyConnection carla = login("c", "Carla");
        assertTrue(handler.startGameFromServer());

        anna.lose();
        ben.lose();
        handler.onClose(anna);
        scheduler.advance(Duration.ZERO);

        assertEquals(List.of(playerId("Anna"), playerId("Ben")), reportedAsLost(carla));
        handler.shutdown();
    }

    private LossyConnection login(String id, String username) {
        LossyConnection connection = new LossyConnection(id);
        handler.onConnect(connection);
        handler.onMessage(connection,
                "{\"type\":\"CONNECT\",\"data\":{\"username\":\"" + username + "\"}}");
        return connection;
    }

    private String playerId(String username) {
        return lobby.members().stream()
                .filter(member -> member.username().equals(username))
                .findFirst().orElseThrow().playerId();
    }

    private static GameStateUpdateMessage lastState(LossyConnection connection) {
        return connection.sent.received().stream()
                .filter(GameStateUpdateMessage.class::isInstance)
                .map(GameStateUpdateMessage.class::cast)
                .reduce((first, second) -> second).orElseThrow();
    }

    private static List<String> reportedAsLost(LossyConnection connection) {
        return connection.sent.received().stream()
                .filter(PlayerUpdatedMessage.class::isInstance)
                .map(message -> ((PlayerUpdatedMessage) message).data())
                .filter(data -> Boolean.FALSE.equals(data.isConnected()))
                .map(PlayerUpdatedMessage.Data::playerId)
                .toList();
    }

    /**
     * Connection that can get lost unnoticed. Like Jetty, it reports the loss on the sending
     * thread as soon as the server sends the next message.
     */
    private final class LossyConnection implements ClientConnection {

        private final FakeConnection sent;
        private boolean lost;
        private boolean reported;

        private LossyConnection(String id) {
            sent = new FakeConnection(id);
        }

        private void lose() {
            lost = true;
        }

        @Override
        public String id() {
            return sent.id();
        }

        @Override
        public void send(String text) {
            if (!lost) {
                sent.send(text);
            } else if (!reported) {
                reported = true;
                handler.onClose(this);
            }
        }

        @Override
        public void close(int status, String reason) {
            sent.close(status, reason);
        }
    }
}
