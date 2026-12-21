package edu.mci.labyrinth.client.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.mci.labyrinth.client.net.ErrorTexts;
import edu.mci.labyrinth.core.BonusType;
import edu.mci.labyrinth.core.Direction;
import edu.mci.labyrinth.core.Position;
import edu.mci.labyrinth.core.Push;
import edu.mci.labyrinth.protocol.model.ErrorCode;
import java.util.Arrays;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("F-308")
class GameEventTextsTest {

    @Test
    void namesOthersAndSpeaksToTheOwnPlayer() {
        assertEquals("Anna ist am Zug.", GameEventTexts.turn("Anna", false));
        assertEquals("Du bist am Zug.", GameEventTexts.turn("Julia", true));
        assertEquals("Anna bleibt stehen.", GameEventTexts.stayed("Anna", false));
        assertEquals("Du bleibst stehen.", GameEventTexts.stayed("Julia", true));
    }

    @Test
    void describesWhereAPushEnters() {
        assertEquals("Zeile 3 von links", GameEventTexts.place(new Push(3, Direction.RIGHT)));
        assertEquals("Zeile 1 von rechts", GameEventTexts.place(new Push(1, Direction.LEFT)));
        assertEquals("Spalte 5 von oben", GameEventTexts.place(new Push(5, Direction.DOWN)));
        assertEquals("Spalte 1 von unten", GameEventTexts.place(new Push(1, Direction.UP)));
        assertEquals("Anna schiebt den Gang in Zeile 3 von links ein.",
                GameEventTexts.pushed("Anna", false, new Push(3, Direction.RIGHT)));
        assertEquals("Du schiebst den Gang in Spalte 1 von unten ein.",
                GameEventTexts.pushed("Julia", true, new Push(1, Direction.UP)));
    }

    @Test
    void namesTheFieldOfAMove() {
        assertEquals("Anna zieht auf Zeile 2, Spalte 4.",
                GameEventTexts.moved("Anna", false, new Position(2, 4)));
        assertEquals("Du ziehst auf Zeile 0, Spalte 1.",
                GameEventTexts.moved("Julia", true, new Position(0, 1)));
    }

    @Test
    void namesTreasuresAndTheWayHome() {
        assertEquals("Anna hat einen Schatz gefunden: Kelch.",
                GameEventTexts.treasureFound("Anna", false, "Kelch"));
        assertEquals("Dein nächstes Ziel: Krone.", GameEventTexts.nextTarget("Krone"));
        assertEquals("Alle Schätze gefunden. Zurück zu deiner Startecke!",
                GameEventTexts.nextTarget(null));
    }

    @Test
    void explainsWhyAPlayerIsGone() {
        assertEquals("Anna wurde wegen Zeitüberschreitung entfernt.",
                GameEventTexts.playerRemoved("Anna", false, "TIMEOUT"));
        assertEquals("Anna hat die Partie verlassen.",
                GameEventTexts.playerRemoved("Anna", false, "LEFT"));
        assertEquals("Du wurdest wegen fehlerhafter Nachrichten entfernt.",
                GameEventTexts.playerRemoved("Julia", true, "PROTOCOL_VIOLATION"));
        assertEquals("Anna wurde aus der Partie entfernt.",
                GameEventTexts.playerRemoved("Anna", false, "KICKED"));
        assertEquals("Anna reagiert nicht und wird in 3 s entfernt.",
                GameEventTexts.timeoutWarning("Anna", false, 3));
        assertTrue(GameEventTexts.timeoutWarning("Julia", true, 3).startsWith("Du reagierst"));
    }

    @Test
    void reportsConnectionAndAi() {
        assertEquals("Anna hat die Verbindung verloren.",
                GameEventTexts.connection("Anna", false));
        assertEquals("Anna ist wieder verbunden.", GameEventTexts.connection("Anna", true));
        assertEquals("Anna lässt jetzt die KI spielen.", GameEventTexts.aiMode("Anna", true));
        assertEquals("Anna spielt wieder selbst.", GameEventTexts.aiMode("Anna", false));
    }

    @Test
    void namesBonusesAndAchievements() {
        assertEquals("Ein Bonus ist erschienen: Tauschen.",
                GameEventTexts.bonusSpawned(BonusType.SWAP));
        assertEquals("Anna sammelt den Bonus Beamen ein.",
                GameEventTexts.bonusCollected("Anna", false, BonusType.BEAM));
        assertEquals("Du setzt den Bonus Zweimal schieben ein.",
                GameEventTexts.bonusUsed("Julia", true, BonusType.PUSH_TWICE));
        assertEquals("Anna erhält das Achievement „LAEUFER“ (+5 Punkte).",
                GameEventTexts.achievement("Anna", false, "LAEUFER", 5));
        long distinct = Arrays.stream(BonusType.values()).map(GameEventTexts::bonusName)
                .distinct().count();
        assertEquals(BonusType.values().length, distinct);
    }

    @Test
    void marksRejectionsWithTheTextOfTheErrorCode() {
        for (ErrorCode code : ErrorCode.values()) {
            String text = GameEventTexts.rejected(code);
            assertTrue(text.startsWith("Abgewiesen: "), code.name());
            assertTrue(text.endsWith(ErrorTexts.forCode(code)), code.name());
        }
    }

    @Test
    @Tag("F-310")
    @Tag("F-314")
    void explainsTheEndOfTheGameAndKeepsUnknownReasonsGeneral() {
        assertEquals("Anna hat alle Schätze gefunden und ist zurück in der Startecke.",
                GameEventTexts.result("HOME_REACHED_ALL_TREASURES", "Anna", false));
        assertEquals("Du hast alle Schätze gefunden und bist zurück in deiner Startecke. "
                + "Du hast gewonnen!",
                GameEventTexts.result("HOME_REACHED_ALL_TREASURES", "Julia", true));
        assertEquals("Die Spielzeit ist abgelaufen. Gewonnen hat Anna.",
                GameEventTexts.result("TIME_UP", "Anna", false));
        assertEquals("Es sind zu wenige Spieler übrig. Du hast gewonnen!",
                GameEventTexts.result("TOO_FEW_PLAYERS", "Julia", true));
        assertEquals("Der Spielleiter hat die Partie abgebrochen. Gewonnen hat Anna.",
                GameEventTexts.result("ADMIN_ABORT", "Anna", false));
        assertEquals("Die Partie ist beendet. Gewonnen hat Anna.",
                GameEventTexts.result("METEOR", "Anna", false));
        assertFalse(GameEventTexts.result("METEOR", "Anna", false).contains("METEOR"));
    }
}
