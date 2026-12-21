package edu.mci.labyrinth.client.viewmodel;

import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import java.util.Objects;

/**
 * German texts for the event list of the game view (F-308).
 *
 * <p>Every text names who did something. For the own player it speaks to the player directly
 * ("Du ziehst …"), for others it uses their name ("Anna zieht …"). Rows and columns are
 * counted from 0, like the coordinates of the standard (Pflichtenheft 1.5). Free text the server
 * sends, such as the reason for a removal or the end of the game, is translated where the
 * values are known (Pflichtenheft 9.8) and replaced by a general text otherwise, because servers
 * of other groups may use other values (F-314).
 */
public final class GameEventTexts {

    private GameEventTexts() {
    }

    /**
     * Returns the text for the start of a turn.
     *
     * @param name name of the player on the move
     * @param own whether it is the own player
     * @return for example {@code Anna ist am Zug.}
     */
    public static String turn(String name, boolean own) {
        return own ? "Du bist am Zug." : name + " ist am Zug.";
    }

    /**
     * Returns the text for a push.
     *
     * @param name name of the player who pushed
     * @param own whether it is the own player
     * @param push moved row or column with direction
     * @return for example {@code Anna schiebt den Gang in Zeile 3 von links ein.}
     */
    public static String pushed(String name, boolean own, Push push) {
        return (own ? "Du schiebst" : name + " schiebt") + " den Gang in " + place(push)
                + " ein.";
    }

    /**
     * Returns where a push enters the board.
     *
     * @param push moved row or column with direction
     * @return for example {@code Zeile 3 von links} for a push to the right
     */
    public static String place(Push push) {
        Objects.requireNonNull(push, "Push");
        return switch (push.direction()) {
            case RIGHT -> "Zeile " + push.index() + " von links";
            case LEFT -> "Zeile " + push.index() + " von rechts";
            case DOWN -> "Spalte " + push.index() + " von oben";
            case UP -> "Spalte " + push.index() + " von unten";
        };
    }

    /**
     * Returns the text for a figure that moved.
     *
     * @param name name of the player who moved
     * @param own whether it is the own player
     * @param field the field the figure moved to
     * @return for example {@code Anna zieht auf Zeile 2, Spalte 4.}
     */
    public static String moved(String name, boolean own, Position field) {
        return (own ? "Du ziehst" : name + " zieht") + " auf Zeile " + field.row() + ", Spalte "
                + field.column() + ".";
    }

    /**
     * Returns the text for a figure that stayed on its field (A-10).
     *
     * @param name name of the player who stayed
     * @param own whether it is the own player
     * @return for example {@code Anna bleibt stehen.}
     */
    public static String stayed(String name, boolean own) {
        return own ? "Du bleibst stehen." : name + " bleibt stehen.";
    }

    /**
     * Returns the text for a found treasure ({@code TREASURE_FOUND}).
     *
     * @param name name of the player who found it
     * @param own whether it is the own player
     * @param treasureName name of the treasure as sent by the server
     * @return for example {@code Anna hat einen Schatz gefunden: Krone.}
     */
    public static String treasureFound(String name, boolean own, String treasureName) {
        return (own ? "Du hast" : name + " hat") + " einen Schatz gefunden: " + treasureName
                + ".";
    }

    /**
     * Returns the text for the next own target ({@code NEXT_TREASURE}), which only the own
     * player sees (A-05).
     *
     * @param treasureName name of the treasure, {@code null} once all treasures are found
     * @return for example {@code Dein nächstes Ziel: Krone.}
     */
    public static String nextTarget(String treasureName) {
        if (treasureName == null) {
            return "Alle Schätze gefunden. Zurück zu deiner Startecke!";
        }
        return "Dein nächstes Ziel: " + treasureName + ".";
    }

    /**
     * Returns the text for the countdown before a player is removed ({@code TIMEOUT_WARNING}).
     *
     * @param name name of the player who does not answer
     * @param own whether it is the own player
     * @param seconds seconds until the removal
     * @return for example {@code Anna reagiert nicht und wird in 3 s entfernt.}
     */
    public static String timeoutWarning(String name, boolean own, int seconds) {
        return own
                ? "Du reagierst nicht und wirst in " + seconds + " s aus der Partie entfernt."
                : name + " reagiert nicht und wird in " + seconds + " s entfernt.";
    }

    /**
     * Returns the text for a player who left or was removed ({@code PLAYER_DISCONNECTED}).
     *
     * @param name name of the player
     * @param own whether it is the own player
     * @param reason reason sent by the server, for example {@code TIMEOUT}
     * @return for example {@code Anna wurde wegen Zeitüberschreitung entfernt.}
     */
    public static String playerRemoved(String name, boolean own, String reason) {
        String who = own ? "Du wurdest" : name + " wurde";
        return switch (reason) {
            case "TIMEOUT" -> who + " wegen Zeitüberschreitung entfernt.";
            case "LEFT" -> own ? "Du hast die Partie verlassen." : name
                    + " hat die Partie verlassen.";
            case "PROTOCOL_VIOLATION" -> who + " wegen fehlerhafter Nachrichten entfernt.";
            default -> who + " aus der Partie entfernt.";
        };
    }

    /**
     * Returns the text for a lost or restored connection ({@code PLAYER_UPDATED}).
     *
     * @param name name of the player
     * @param connected whether the player is connected now
     * @return for example {@code Anna hat die Verbindung verloren.}
     */
    public static String connection(String name, boolean connected) {
        return connected
                ? name + " ist wieder verbunden."
                : name + " hat die Verbindung verloren.";
    }

    /**
     * Returns the text for a player handing the moves to the AI or taking them back
     * ({@code PLAYER_UPDATED}).
     *
     * @param name name of the player
     * @param aiControlled whether the AI plays for the player now
     * @return for example {@code Anna lässt jetzt die KI spielen.}
     */
    public static String aiMode(String name, boolean aiControlled) {
        return aiControlled
                ? name + " lässt jetzt die KI spielen."
                : name + " spielt wieder selbst.";
    }

    /**
     * Returns the text for a bonus that appeared on the board ({@code BONUS_SPAWNED}).
     *
     * @param bonus type of the bonus
     * @return for example {@code Ein Bonus ist erschienen: Beamen.}
     */
    public static String bonusSpawned(BonusType bonus) {
        return "Ein Bonus ist erschienen: " + bonusName(bonus) + ".";
    }

    /**
     * Returns the text for a collected bonus ({@code BONUS_COLLECTED}).
     *
     * @param name name of the player
     * @param own whether it is the own player
     * @param bonus type of the bonus
     * @return for example {@code Anna sammelt den Bonus Beamen ein.}
     */
    public static String bonusCollected(String name, boolean own, BonusType bonus) {
        return (own ? "Du sammelst" : name + " sammelt") + " den Bonus " + bonusName(bonus)
                + " ein.";
    }

    /**
     * Returns the text for a used bonus ({@code BONUS_USED}).
     *
     * @param name name of the player
     * @param own whether it is the own player
     * @param bonus type of the bonus
     * @return for example {@code Anna setzt den Bonus Beamen ein.}
     */
    public static String bonusUsed(String name, boolean own, BonusType bonus) {
        return (own ? "Du setzt" : name + " setzt") + " den Bonus " + bonusName(bonus) + " ein.";
    }

    /**
     * Returns the text for an unlocked achievement ({@code ACHIEVEMENT_UNLOCKED}).
     *
     * @param name name of the player
     * @param own whether it is the own player
     * @param achievement name of the achievement as sent by the server
     * @param points points awarded for it
     * @return for example {@code Anna erhält das Achievement „LAEUFER“ (+5 Punkte).}
     */
    public static String achievement(String name, boolean own, String achievement, int points) {
        return (own ? "Du erhältst" : name + " erhält") + " das Achievement „" + achievement
                + "“ (+" + points + " Punkte).";
    }

    /**
     * Returns the text for a command the server rejected ({@code ERROR}).
     *
     * @param code error code of the standard
     * @return the understandable message of {@link ErrorTexts}, marked as rejection
     */
    public static String rejected(ErrorCode code) {
        return "Abgewiesen: " + ErrorTexts.forCode(code);
    }

    /**
     * Returns why the game ended and who won ({@code GAME_OVER}).
     *
     * @param reason reason sent by the server, for example {@code TIME_UP}
     * @param winner name of the winner
     * @param own whether the own player won
     * @return for example {@code Die Spielzeit ist abgelaufen. Gewonnen hat Anna.}
     */
    public static String result(String reason, String winner, boolean own) {
        String won = own ? "Du hast gewonnen!" : "Gewonnen hat " + winner + ".";
        return switch (reason) {
            case "HOME_REACHED_ALL_TREASURES" -> own
                    ? "Du hast alle Schätze gefunden und bist zurück in deiner Startecke. " + won
                    : winner + " hat alle Schätze gefunden und ist zurück in der Startecke.";
            case "TIME_UP" -> "Die Spielzeit ist abgelaufen. " + won;
            case "TOO_FEW_PLAYERS" -> "Es sind zu wenige Spieler übrig. " + won;
            case "ADMIN_ABORT" -> "Der Spielleiter hat die Partie abgebrochen. " + won;
            default -> "Die Partie ist beendet. " + won;
        };
    }

    /**
     * Returns the German name of a bonus.
     *
     * @param bonus type of the bonus
     * @return for example {@code Beamen}
     */
    public static String bonusName(BonusType bonus) {
        return switch (bonus) {
            case BEAM -> "Beamen";
            case SWAP -> "Tauschen";
            case PUSH_FIXED -> "Feste Gänge schieben";
            case PUSH_TWICE -> "Zweimal schieben";
        };
    }
}
