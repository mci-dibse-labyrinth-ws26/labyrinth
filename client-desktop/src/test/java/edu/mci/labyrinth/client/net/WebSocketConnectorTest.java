package edu.mci.labyrinth.client.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.model.ServerEntry;
import edu.mci.labyrinth.protocol.message.Message;
import edu.mci.labyrinth.protocol.message.command.ConnectMessage;
import edu.mci.labyrinth.protocol.message.command.DisconnectMessage;
import edu.mci.labyrinth.protocol.message.event.ServerInfoMessage;
import java.io.IOException;
import java.net.ConnectException;
import java.net.ProtocolException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class WebSocketConnectorTest {

    private static final String SERVER_INFO = "{\"type\":\"SERVER_INFO\",\"data\":{"
            + "\"serverVersion\":\"1.0.0\",\"serverTime\":\"2026-12-14T10:00:00Z\","
            + "\"motd\":\"Willkommen\"}}";

    /** Records what the connector reports, in order. */
    private static final class RecordingListener implements ServerConnection.Listener {

        private final BlockingQueue<Object> events = new LinkedBlockingQueue<>();

        @Override
        public void onOpen(ServerConnection connection) {
            events.add("open");
        }

        @Override
        public void onMessage(Message message) {
            events.add(message);
        }

        @Override
        public void onClose(int statusCode, String reason) {
            events.add("close " + statusCode + " " + reason);
        }

        @Override
        public void onError(Throwable error) {
            events.add(error);
        }

        Object next() throws InterruptedException {
            Object event = events.poll(5, TimeUnit.SECONDS);
            assertNotNull(event, "No event from the connection");
            return event;
        }

        Object nextOrNull() throws InterruptedException {
            return events.poll(300, TimeUnit.MILLISECONDS);
        }
    }

    private final WebSocketConnector connector = new WebSocketConnector();
    private final RecordingListener listener = new RecordingListener();
    private MiniWebSocketServer server;

    @AfterEach
    void stopServer() throws IOException {
        if (server != null) {
            server.close();
        }
    }

    private ServerConnection connect() throws Exception {
        ServerEntry entry = ServerEntry.direct("localhost", server.port());
        return connector.connect(entry, listener).get(5, TimeUnit.SECONDS);
    }

    private ServerConnection connectWithLimit(int maxMessageChars) throws Exception {
        WebSocketConnector limited =
                new WebSocketConnector(HttpClient.newHttpClient(), maxMessageChars);
        ServerEntry entry = ServerEntry.direct("localhost", server.port());
        return limited.connect(entry, listener).get(5, TimeUnit.SECONDS);
    }

    @Test
    @Tag("F-203")
    void opensTheGameEndpoint() throws Exception {
        server = MiniWebSocketServer.greeting();

        connect();

        assertEquals("/game", server.requestedPath());
        assertEquals("open", listener.next());
    }

    @Test
    @Tag("F-303")
    void decodesTheMessagesOfTheServer() throws Exception {
        server = MiniWebSocketServer.greeting(SERVER_INFO);

        connect();

        assertEquals("open", listener.next());
        ServerInfoMessage info = assertInstanceOf(ServerInfoMessage.class, listener.next());
        assertEquals("Willkommen", info.data().motd());
    }

    @Test
    @Tag("F-303")
    void encodesCommandsAsJson() throws Exception {
        server = MiniWebSocketServer.greeting();
        ServerConnection connection = connect();

        connection.send(new ConnectMessage(new ConnectMessage.Data("Julia", null)));

        assertEquals("{\"type\":\"CONNECT\",\"data\":{\"username\":\"Julia\"}}", server.receive());
    }

    @Test
    void joinsAMessageSentInSeveralFrames() throws Exception {
        server = MiniWebSocketServer.greeting();
        connect();
        assertEquals("open", listener.next());

        server.sendInTwoParts(SERVER_INFO.substring(0, 20), SERVER_INFO.substring(20));

        assertInstanceOf(ServerInfoMessage.class, listener.next());
    }

    @Test
    @Tag("NF-05")
    void acceptsAMessageUpToTheLimit() throws Exception {
        server = MiniWebSocketServer.greeting();
        connectWithLimit(SERVER_INFO.length());
        assertEquals("open", listener.next());

        server.sendInTwoParts(SERVER_INFO.substring(0, 20), SERVER_INFO.substring(20));

        assertInstanceOf(ServerInfoMessage.class, listener.next());
    }

    @Test
    @Tag("NF-05")
    void endsTheConnectionWhenAMessageGrowsBeyondTheLimit() throws Exception {
        server = MiniWebSocketServer.greeting();
        connectWithLimit(50);
        assertEquals("open", listener.next());

        // The message never ends: without a limit the client would collect it forever.
        server.sendUnfinished("x".repeat(30), "x".repeat(30));

        assertInstanceOf(ProtocolException.class, listener.next());
        assertNull(listener.nextOrNull());
    }

    @Test
    void rejectsALimitBelowOneCharacter() {
        HttpClient http = HttpClient.newHttpClient();

        assertThrows(IllegalArgumentException.class, () -> new WebSocketConnector(http, 0));
    }

    @Test
    @Tag("F-314")
    void skipsUnknownAndInvalidMessages() throws Exception {
        server = MiniWebSocketServer.greeting(
                "{\"type\":\"SOMETHING_NEW\",\"data\":{}}",
                "not json",
                "{\"type\":\"SERVER_INFO\",\"data\":{}}",
                SERVER_INFO);

        connect();

        assertEquals("open", listener.next());
        assertInstanceOf(ServerInfoMessage.class, listener.next());
        assertNull(listener.nextOrNull());
    }

    @Test
    void reportsAConnectionClosedByTheServer() throws Exception {
        server = MiniWebSocketServer.greeting();
        connect();
        assertEquals("open", listener.next());

        server.sendClose(1001, "Server stopped");

        assertEquals("close 1001 Server stopped", listener.next());
    }

    @Test
    void sendsPendingCommandsBeforeClosingQuietly() throws Exception {
        server = MiniWebSocketServer.greeting();
        ServerConnection connection = connect();
        assertEquals("open", listener.next());

        connection.send(new DisconnectMessage(new DisconnectMessage.Data()));
        connection.close();
        connection.close();

        assertEquals("{\"type\":\"DISCONNECT\",\"data\":{}}", server.receive());
        assertTrue(server.awaitClose());
        assertNull(listener.nextOrNull());

        connection.send(new DisconnectMessage(new DisconnectMessage.Data()));
    }

    @Test
    void failsForAnAddressWithoutGameServer() throws Exception {
        server = MiniWebSocketServer.rejectingHandshake();
        ServerEntry entry = ServerEntry.direct("localhost", server.port());

        ExecutionException failure = assertThrows(ExecutionException.class,
                () -> connector.connect(entry, listener).get(5, TimeUnit.SECONDS));

        assertInstanceOf(WebSocketHandshakeException.class, failure.getCause());
        assertEquals("Unter dieser Adresse läuft kein Spielserver für das Labyrinth.",
                ErrorTexts.forConnectionFailure(failure));
    }

    @Test
    void failsForAServerThatIsNotRunning() throws Exception {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        ServerEntry entry = ServerEntry.direct("localhost", freePort);

        ExecutionException failure = assertThrows(ExecutionException.class,
                () -> connector.connect(entry, listener).get(5, TimeUnit.SECONDS));

        assertInstanceOf(ConnectException.class, ErrorTexts.unwrap(failure));
        assertNull(listener.nextOrNull());
    }

    @Test
    void buildsTheAddressOfTheGameEndpoint() {
        assertEquals(URI.create("ws://localhost:9000/game"),
                WebSocketConnector.gameUri(ServerEntry.direct("localhost", 9000)));
        assertEquals(URI.create("ws://[::1]:9100/game"),
                WebSocketConnector.gameUri(ServerEntry.direct("::1", 9100)));
    }

    @Test
    void rejectsAnInvalidAddressWithoutConnecting() {
        ServerEntry entry = ServerEntry.direct("bad host", 9000);

        ExecutionException failure = assertThrows(ExecutionException.class,
                () -> connector.connect(entry, listener).get(5, TimeUnit.SECONDS));

        assertInstanceOf(IllegalArgumentException.class, failure.getCause());
    }

    @Test
    void rejectsAMissingMessage() throws Exception {
        server = MiniWebSocketServer.greeting();
        ServerConnection connection = connect();

        assertThrows(NullPointerException.class, () -> connection.send(null));
    }
}
