package edu.mci.labyrinth.client.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.WebSocketHandshakeException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-308")
class ErrorTextsTest {

    @Test
    void hasAnOwnMessageForEveryErrorCode() {
        Set<String> texts = new HashSet<>();
        for (ErrorCode code : ErrorCode.values()) {
            String text = ErrorTexts.forCode(code);
            assertFalse(text.isBlank(), code.name());
            assertFalse(text.contains(code.name()), code.name());
            assertTrue(text.endsWith("."), code.name());
            texts.add(text);
        }
        assertEquals(ErrorCode.values().length, texts.size());
    }

    @Test
    @Tag("V-16")
    void explainsRejectedLogins() {
        assertTrue(ErrorTexts.forCode(ErrorCode.USERNAME_TAKEN).contains("Benutzername"));
        assertTrue(ErrorTexts.forCode(ErrorCode.LOBBY_FULL).contains("voll"));
        assertTrue(ErrorTexts.forCode(ErrorCode.GAME_ALREADY_STARTED).contains("Partie"));
    }

    @Test
    void rejectsAMissingCode() {
        assertThrows(NullPointerException.class, () -> ErrorTexts.forCode(null));
    }

    @Test
    void explainsAServerThatIsNotRunning() {
        String text = ErrorTexts.forConnectionFailure(
                new CompletionException(new ConnectException("Connection refused")));

        assertEquals("Der Server ist nicht erreichbar. Bitte Host und Port prüfen.", text);
    }

    @Test
    void explainsATimeout() {
        String text = ErrorTexts.forConnectionFailure(
                new ExecutionException(new HttpConnectTimeoutException("timed out")));

        assertEquals("Der Server antwortet nicht. Bitte Host und Port prüfen.", text);
    }

    @Test
    void explainsAnAddressWithoutGameServer() {
        String text = ErrorTexts.forConnectionFailure(
                new CompletionException(new WebSocketHandshakeException(null)));

        assertEquals("Unter dieser Adresse läuft kein Spielserver für das Labyrinth.", text);
    }

    @Test
    void explainsAnUnknownHostInsideAnIoException() {
        String text = ErrorTexts.forConnectionFailure(new CompletionException(
                new IOException("failed", new UnknownHostException("nowhere"))));

        assertEquals("Der Host ist unbekannt. Bitte die Adresse prüfen.", text);
    }

    @Test
    void hasAGeneralMessageForOtherFailures() {
        assertEquals("Die Verbindung zum Server ist fehlgeschlagen.",
                ErrorTexts.forConnectionFailure(new IOException("broken")));
        assertEquals("Die Verbindung zum Server ist fehlgeschlagen.",
                ErrorTexts.forConnectionFailure(null));
    }

    @Test
    void keepsAFailureWithoutWrapper() {
        IOException failure = new IOException("broken");

        assertSame(failure, ErrorTexts.unwrap(new CompletionException(failure)));
        assertSame(failure, ErrorTexts.unwrap(failure));
    }
}
