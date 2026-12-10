# 0009. Windows und macOS vor Abgaben per Knopfdruck in der Pipeline prüfen

- Status: angenommen
- Datum: 10.12.2026
- Entschieden von: Technikverantwortung

## Kontext

Die Software muss unter Windows, macOS und Linux laufen (Pflichtenheft NF-08,
Risiko R-06). Die Pipeline baut und testet bei jedem Pull Request nur unter
Linux ([ADR 0007](0007-ci-mit-github-actions.md)). Windows und macOS galten
als abgedeckt, weil das Team darauf arbeitet. Das hängt aber davon ab, wer
gerade welchen Stand lokal baut, und lässt sich im Nachhinein nicht belegen.

Der Testplan sieht deshalb vor, die automatisierten Tests vor jeder Abgabe
zusätzlich unter Windows und macOS laufen zu lassen (Testplan 3.1, 3.4, 4.1)
und den Start der Programme auf allen drei Systemen von Hand zu prüfen
(Testplan 4.4). Am 11.11.2026 wurde festgelegt, dafür einen eigenen Workflow
zu verwenden, der von Hand gestartet wird.

## Entscheidung

- Ein zweiter Workflow **Plattformtest** (`.github/workflows/plattformtest.yml`)
  baut und testet mit `./gradlew build --continue` auf `windows-latest` und
  `macos-latest`, mit denselben Schritten wie `build.yml`.
- Auslöser: **von Hand** (`workflow_dispatch`), vor jeder Abgabe mit
  lauffähiger Software (Checkliste in [`devops.md`, Abschnitt 7](../devops.md#7-releases-und-tags)).
  Zusätzlich bei einem **Pull Request, der den Workflow selbst ändert**.
- Beide Systeme laufen immer zu Ende (`fail-fast: false`), damit jeder Lauf
  beide Ergebnisse zeigt.
- Der Plattformtest ist **keine Pflicht-Prüfung** im Branch-Schutz. Pflicht
  bleibt allein `build` ([ADR 0008](0008-main-mit-ruleset-schuetzen.md)).
- Der Start der Programme mit Oberfläche bleibt ein manueller Test mit
  Testprotokoll (`docs/testprotokolle/`).

## Begründung

- Vor einer Abgabe steht schwarz auf weiß fest, dass Build und Tests auf allen
  drei Systemen grün sind, mit Lauf und Berichten als Nachweis.
- Im Alltag kostet es nichts: Pull Requests werden weiter nur unter Linux
  gebaut, wie in ADR 0007 begründet.
- Ein Workflow, der nur von Hand startet, lässt sich erst aufrufen, wenn er auf
  `main` liegt. Der Auslöser für Pull Requests mit Pfadfilter prüft Änderungen
  am Workflow schon vor dem Merge, ohne andere Pull Requests zu verlangsamen.
- Eine eigene Datei statt einer Bedingung in `build.yml` hält die
  Pflicht-Prüfung `build` unverändert und einfach.
- Was die Pipeline nicht kann, nämlich Fenster öffnen und eine Partie spielen,
  prüfen Menschen und halten es im Testprotokoll fest.

## Betrachtete Alternativen

- **Matrix mit drei Systemen in `build.yml` bei jedem Pull Request:**
  dreifache Laufzeit bei jeder Änderung, in ADR 0007 bereits verworfen.
- **Matrix bei jedem Push auf `main`:** läuft nach jedem Merge, obwohl das
  Ergebnis nur vor Abgaben gebraucht wird; rote Läufe zwischen Abgaben würden
  leicht übersehen.
- **Zeitgesteuert, z. B. jede Nacht:** dasselbe Problem, dazu Läufe ohne
  Änderung.
- **Nur manuelle Tests auf den Rechnern im Team:** nicht reproduzierbar und
  abhängig davon, wer erreichbar ist; ohne Pipeline-Lauf kein Nachweis für die
  automatisierten Tests.

## Konsequenzen

- Vor jeder Abgabe mit lauffähiger Software wird der Plattformtest von Hand
  gestartet. Das steht in der Checkliste in `devops.md`, Abschnitt 7.
- Ein Fehler, der nur unter Windows oder macOS auftritt, fällt erst vor der
  Abgabe auf. Wer früher prüfen will, startet den Workflow jederzeit selbst.
- Beide Workflows verwenden dieselben Actions. Eine neue Hauptversion wird in
  beiden Dateien eingetragen (`devops.md`, 5.7).
