package edu.mci.labyrinth.client.net;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Stand-in for a game server in tests: a small WebSocket server after RFC 6455 for one client,
 * with text and close frames only. The JDK has no WebSocket server of its own.
 */
final class MiniWebSocketServer implements AutoCloseable {

    private static final String ACCEPT_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final int TEXT = 0x1;
    private static final int CONTINUATION = 0x0;
    private static final int CLOSE = 0x8;
    private static final int PING = 0x9;
    private static final int PONG = 0xA;

    private final ServerSocket serverSocket;
    private final boolean acceptHandshake;
    private final List<String> greeting;
    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();
    private final CountDownLatch closeReceived = new CountDownLatch(1);
    private final CountDownLatch handshakeDone = new CountDownLatch(1);

    private volatile Socket client;
    private volatile String requestedPath;

    private MiniWebSocketServer(boolean acceptHandshake, List<String> greeting) throws IOException {
        this.acceptHandshake = acceptHandshake;
        this.greeting = greeting;
        serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread thread = new Thread(this::run, "mini-websocket-server");
        thread.setDaemon(true);
        thread.start();
    }

    /** Starts a server that sends the given messages right after the handshake. */
    static MiniWebSocketServer greeting(String... messages) throws IOException {
        return new MiniWebSocketServer(true, List.of(messages));
    }

    /** Starts a server that answers the handshake with 404, like a server without /game. */
    static MiniWebSocketServer rejectingHandshake() throws IOException {
        return new MiniWebSocketServer(false, List.of());
    }

    int port() {
        return serverSocket.getLocalPort();
    }

    String requestedPath() throws InterruptedException {
        handshakeDone.await(5, TimeUnit.SECONDS);
        return requestedPath;
    }

    /** Waits for the next text message of the client. */
    String receive() throws InterruptedException {
        String text = received.poll(5, TimeUnit.SECONDS);
        assertNotNull(text, "No message from the client");
        return text;
    }

    /** Returns whether the client sent a close frame within a few seconds. */
    boolean awaitClose() throws InterruptedException {
        return closeReceived.await(5, TimeUnit.SECONDS);
    }

    void send(String text) throws IOException {
        writeFrame(true, TEXT, text.getBytes(StandardCharsets.UTF_8));
    }

    /** Sends one text message split into two frames. */
    void sendInTwoParts(String first, String second) throws IOException {
        writeFrame(false, TEXT, first.getBytes(StandardCharsets.UTF_8));
        writeFrame(true, CONTINUATION, second.getBytes(StandardCharsets.UTF_8));
    }

    /** Sends the start of a text message in several frames without ever finishing it. */
    void sendUnfinished(String... parts) throws IOException {
        for (int i = 0; i < parts.length; i++) {
            writeFrame(false, i == 0 ? TEXT : CONTINUATION,
                    parts[i].getBytes(StandardCharsets.UTF_8));
        }
    }

    void sendClose(int statusCode, String reason) throws IOException {
        byte[] text = reason.getBytes(StandardCharsets.UTF_8);
        ByteBuffer payload = ByteBuffer.allocate(2 + text.length);
        payload.putShort((short) statusCode).put(text);
        writeFrame(true, CLOSE, payload.array());
    }

    @Override
    public void close() throws IOException {
        serverSocket.close();
        Socket socket = client;
        if (socket != null) {
            socket.close();
        }
    }

    private void run() {
        try (Socket socket = serverSocket.accept()) {
            client = socket;
            InputStream in = socket.getInputStream();
            if (!handshake(in, socket.getOutputStream())) {
                return;
            }
            for (String message : greeting) {
                send(message);
            }
            readFrames(in);
        } catch (IOException e) {
            // The test closed the server or the client went away.
        }
    }

    private boolean handshake(InputStream in, OutputStream out) throws IOException {
        String requestLine = readLine(in);
        requestedPath = requestLine.split(" ")[1];
        String key = null;
        for (String line = readLine(in); !line.isEmpty(); line = readLine(in)) {
            int colon = line.indexOf(':');
            if (line.substring(0, colon).trim().equalsIgnoreCase("Sec-WebSocket-Key")) {
                key = line.substring(colon + 1).trim();
            }
        }
        String response = acceptHandshake
                ? "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\n"
                        + "Connection: Upgrade\r\nSec-WebSocket-Accept: " + accept(key) + "\r\n\r\n"
                : "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.US_ASCII));
        out.flush();
        handshakeDone.countDown();
        return acceptHandshake;
    }

    private void readFrames(InputStream in) throws IOException {
        ByteArrayOutputStream message = new ByteArrayOutputStream();
        while (true) {
            int first = in.read();
            if (first < 0) {
                return;
            }
            boolean fin = (first & 0x80) != 0;
            int opcode = first & 0x0F;
            int second = in.read();
            long length = second & 0x7F;
            if (length == 126) {
                length = ByteBuffer.wrap(in.readNBytes(2)).getShort() & 0xFFFF;
            } else if (length == 127) {
                length = ByteBuffer.wrap(in.readNBytes(8)).getLong();
            }
            byte[] mask = (second & 0x80) != 0 ? in.readNBytes(4) : new byte[4];
            byte[] payload = in.readNBytes((int) length);
            for (int i = 0; i < payload.length; i++) {
                payload[i] ^= mask[i % 4];
            }
            if (opcode == CLOSE) {
                closeReceived.countDown();
                writeFrame(true, CLOSE, payload);
                return;
            }
            if (opcode == PING) {
                writeFrame(true, PONG, payload);
                continue;
            }
            message.write(payload);
            if (fin) {
                received.add(message.toString(StandardCharsets.UTF_8));
                message.reset();
            }
        }
    }

    private synchronized void writeFrame(boolean fin, int opcode, byte[] payload)
            throws IOException {
        OutputStream out = client.getOutputStream();
        out.write((fin ? 0x80 : 0) | opcode);
        if (payload.length < 126) {
            out.write(payload.length);
        } else {
            out.write(126);
            out.write(ByteBuffer.allocate(2).putShort((short) payload.length).array());
        }
        out.write(payload);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int b = in.read(); b >= 0 && b != '\n'; b = in.read()) {
            if (b != '\r') {
                line.write(b);
            }
        }
        return line.toString(StandardCharsets.US_ASCII);
    }

    private static String accept(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((key + ACCEPT_GUID).getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
