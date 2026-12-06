package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * WebSocket client for tests, built on the JDK's {@code java.net.http} like the desktop client
 * (Pflichtenheft 4.3).
 */
final class TestClient implements AutoCloseable {

    /** Generous, because the first connection of a test run also starts Jetty (cold start). */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final MessageCodec CODEC = new MessageCodec();

    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();
    private final CompletableFuture<Integer> closed = new CompletableFuture<>();
    private final AtomicInteger pings = new AtomicInteger();
    private final WebSocket webSocket;

    private TestClient(URI uri) {
        webSocket = HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(uri, new Listener())
                .orTimeout(TIMEOUT.toSeconds(), TimeUnit.SECONDS)
                .join();
    }

    /** Connects to the game endpoint of a server on this machine. */
    static TestClient connect(int port) {
        return new TestClient(URI.create("ws://localhost:" + port + LabyrinthServer.GAME_PATH));
    }

    /** Sends a text and waits until it has been handed to the network. */
    void send(String text) {
        webSocket.sendText(text, true).orTimeout(TIMEOUT.toSeconds(), TimeUnit.SECONDS).join();
    }

    /** Waits for the next message from the server. */
    Message receive() throws Exception {
        String text = received.poll(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        if (text == null) {
            throw new AssertionError("No message from the server within " + TIMEOUT);
        }
        return CODEC.decode(text);
    }

    /** Waits until the server closes the connection and returns the close status. */
    int awaitClose() throws Exception {
        return closed.get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Returns whether the server has closed the connection. */
    boolean isClosed() {
        return closed.isDone();
    }

    /** Number of WebSocket pings received; the JDK client answers each with a pong. */
    int pings() {
        return pings.get();
    }

    @Override
    public void close() {
        webSocket.abort();
    }

    private final class Listener implements WebSocket.Listener {

        private final StringBuilder partial = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            partial.append(data);
            if (last) {
                received.add(partial.toString());
                partial.setLength(0);
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onPing(WebSocket socket, ByteBuffer message) {
            pings.incrementAndGet();
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
            closed.complete(statusCode);
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            closed.completeExceptionally(error);
        }
    }
}
