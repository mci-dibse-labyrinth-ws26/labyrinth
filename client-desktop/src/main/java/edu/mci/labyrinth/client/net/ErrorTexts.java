package edu.mci.labyrinth.client.net;

import edu.mci.labyrinth.protocol.model.ErrorCode;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.net.http.WebSocketHandshakeException;
import java.nio.channels.UnresolvedAddressException;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Translates error codes of the protocol standard and connection failures into messages the
 * player understands (F-308).
 *
 * <p>The texts are German, like the rest of the user interface. The message a server sends
 * along with an error code is not shown, because servers of other groups may word it in any
 * language.
 */
public final class ErrorTexts {

    /** Shown when the connection to the game server ends without the player leaving. */
    public static final String CONNECTION_LOST = "Die Verbindung zum Server wurde getrennt.";

    private ErrorTexts() {
    }

    /**
     * Returns the message for an error code sent by the game server.
     *
     * @param code error code from an {@code ERROR} message
     * @return German message for the player
     * @throws NullPointerException if the code is {@code null}
     */
    public static String forCode(ErrorCode code) {
        Objects.requireNonNull(code, "Error code");
        return switch (code) {
            case GENERAL_ERROR -> "Auf dem Server ist ein unerwarteter Fehler aufgetreten.";
            case INVALID_COMMAND -> "Der Server hat die Anfrage nicht verstanden.";
            case PLAYER_NOT_CONNECTED -> "Du bist nicht mehr mit der Partie verbunden.";
            case NOT_YOUR_TURN -> "Du bist gerade nicht am Zug.";
            case INVALID_TURN_PHASE -> "Diese Aktion ist gerade nicht möglich.";
            case INVALID_PUSH -> "Dieser Schiebezug ist nicht erlaubt.";
            case TARGET_UNREACHABLE -> "Dieses Feld ist von deiner Figur aus nicht erreichbar.";
            case POSITION_OCCUPIED -> "Auf diesem Feld steht bereits eine Figur.";
            case REVERSING_PATH_FORBIDDEN ->
                    "Der letzte Schiebezug darf nicht direkt rückgängig gemacht werden.";
            case BONUS_NOT_AVAILABLE -> "Diesen Bonus hast du nicht.";
            case INVALID_BONUS_TARGET -> "Dieses Ziel ist für den Bonus nicht zulässig.";
            case LOBBY_FULL -> "Die Lobby ist voll. Bitte einen anderen Server wählen.";
            case USERNAME_TAKEN ->
                    "Dieser Benutzername ist auf dem Server schon vergeben. Bitte einen anderen "
                            + "wählen.";
            case GAME_ALREADY_STARTED ->
                    "Auf diesem Server läuft bereits eine Partie. Bitte später erneut versuchen.";
            case NOT_ADMIN -> "Nur der Admin darf die Partie konfigurieren und starten.";
            case NOT_ENOUGH_PLAYERS -> "Für den Start sind mindestens zwei Spieler nötig.";
            case INVALID_CONFIG ->
                    "Der Server hat die Konfiguration abgelehnt. Bitte Spielfeldgröße, Schätze "
                            + "und Spielzeit prüfen.";
        };
    }

    /**
     * Returns the message for a connection to the game server that could not be opened.
     *
     * @param failure the exception the connection attempt ended with, possibly wrapped in a
     *     {@link CompletionException} or {@link ExecutionException}
     * @return German message for the player
     */
    public static String forConnectionFailure(Throwable failure) {
        Throwable cause = unwrap(failure);
        if (cause instanceof HttpTimeoutException) {
            return "Der Server antwortet nicht. Bitte Host und Port prüfen.";
        }
        if (cause instanceof WebSocketHandshakeException) {
            return "Unter dieser Adresse läuft kein Spielserver für das Labyrinth.";
        }
        if (cause instanceof UnknownHostException || cause instanceof UnresolvedAddressException) {
            return "Der Host ist unbekannt. Bitte die Adresse prüfen.";
        }
        if (cause instanceof ConnectException) {
            return "Der Server ist nicht erreichbar. Bitte Host und Port prüfen.";
        }
        return "Die Verbindung zum Server ist fehlgeschlagen.";
    }

    /**
     * Removes the wrappers that asynchronous calls put around the actual failure.
     *
     * @param failure the reported exception, may be {@code null}
     * @return the innermost relevant cause, or the failure itself
     */
    static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        // java.net.http reports some failures as an IOException around the real cause.
        if (current != null && current.getCause() != null
                && !(current instanceof WebSocketHandshakeException)
                && (current.getCause() instanceof ConnectException
                        || current.getCause() instanceof UnresolvedAddressException
                        || current.getCause() instanceof UnknownHostException
                        || current.getCause() instanceof HttpTimeoutException)) {
            current = current.getCause();
        }
        return current;
    }
}
