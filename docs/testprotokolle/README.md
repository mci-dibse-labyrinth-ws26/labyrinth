# Testprotokolle

Was sich nicht automatisch prüfen lässt, wird von Hand getestet und hier mit
einem Testprotokoll nachgewiesen (Pflichtenheft 11.2, Testplan 4.4).

| Manueller Test | Anforderung | Protokoll schreibt |
|---|---|---|
| Plattformtest und GUI-Funktionstest: Start und kurzer Funktionstest unter Windows, macOS, Linux | NF-08 | DevOps, mit Ergebnissen der Teammitglieder |
| Prüfung gegen den gemeinsamen Verzeichnisserver | F-101 bis F-104 | wer AIP6-37 bearbeitet |
| Benutzertest mit 3 Personen, inkl. Darstellung bei 1280 × 720 und 15 × 15 | NF-07 | Gruppenmanagement |
| Interop mit mindestens einer anderen Gruppe | NF-12 | Schnittstellenvertretung |

## So geht's

1. [`vorlage.md`](vorlage.md) kopieren und benennen:
   `JJJJ-MM-TT-<test>.md`, z. B. `2026-12-15-plattformtest.md`.
2. Kopf ausfüllen. Version steht in `gradle.properties`, den Commit zeigt
   `git log -1 --format=%h`.
3. Prüfschritte durchführen und Ergebnis je Schritt eintragen. Bei einem
   Fehler: Jira-Ticket vom Typ Bug anlegen (Testplan 7.3) und den Key in die
   Bemerkung schreiben.
4. Per Pull Request einchecken, **vor** dem Git-Tag der Abgabe
   ([`devops.md`, Abschnitt 7](../devops.md#7-releases-und-tags)).
   PR-Titel z. B. `test(AIP6-17): add platform test protocol for 2026-12-15`.

Ein eingechecktes Protokoll wird nicht mehr geändert. Wird nachgetestet,
entsteht ein neues Protokoll.
