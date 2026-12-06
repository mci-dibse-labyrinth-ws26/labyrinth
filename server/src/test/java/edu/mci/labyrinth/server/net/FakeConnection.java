package edu.mci.labyrinth.server.net;

import edu.mci.labyrinth.protocol.codec.MessageCodec;
import edu.mci.labyrinth.protocol.message.Message;
import java.util.ArrayList;
import java.util.List;

/**
 * Connection for tests without a network: remembers what the server sent and whether it closed
 * the connection.
 */
final class FakeConnection implements ClientConnection {

    private static final MessageCodec CODEC = new MessageCodec();

    private final String id;
    private final List<String> sent = new ArrayList<>();
    private int closeStatus = -1;

    FakeConnection(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public void send(String text) {
        sent.add(text);
    }

    @Override
    public void close(int status, String reason) {
        closeStatus = status;
    }

    /** Returns all messages the server sent, decoded. */
    List<Message> received() {
        List<Message> messages = new ArrayList<>();
        for (String text : sent) {
            try {
                messages.add(CODEC.decode(text));
            } catch (Exception exception) {
                throw new AssertionError("Server sent invalid JSON: " + text, exception);
            }
        }
        return messages;
    }

    /** Returns the last message the server sent, decoded. */
    Message last() {
        List<Message> messages = received();
        return messages.get(messages.size() - 1);
    }

    boolean isClosed() {
        return closeStatus >= 0;
    }

    int closeStatus() {
        return closeStatus;
    }
}
