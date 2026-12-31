# Architekturentscheidungen (ADRs)

Hier halten wir Entscheidungen fest, die das Projekt langfristig prägen: was
entschieden wurde, warum, und welche Alternativen verworfen wurden. Wie und
warum wir das tun, steht in [ADR 0001](0001-architekturentscheidungen-festhalten.md).

| Nr. | Entscheidung | Status | Datum |
|---|---|---|---|
| [0001](0001-architekturentscheidungen-festhalten.md) | Architekturentscheidungen als ADRs festhalten | angenommen | 08.10.2026 |
| [0002](0002-ein-repository-mit-modulen.md) | Ein Repository mit Modulen | angenommen, teilweise ersetzt durch 0005 | 30.09.2026 |
| [0003](0003-gradle-als-build-werkzeug.md) | Gradle als Build-Werkzeug | angenommen | 30.09.2026 |
| [0004](0004-jdk-21-temurin.md) | JDK 21 (Eclipse Temurin) über die Gradle-Toolchain | angenommen | 30.09.2026 |
| [0005](0005-kein-eigener-verzeichnisserver.md) | Kein eigener Verzeichnisserver | angenommen | 11.10.2026 |
| [0006](0006-jira-ueber-ticket-key-verknuepfen.md) | Jira und GitHub über den Ticket-Key verknüpfen | angenommen | 25.10.2026 |
| [0007](0007-ci-mit-github-actions.md) | Build und Tests mit GitHub Actions automatisieren | angenommen | 26.10.2026 |
| [0008](0008-main-mit-ruleset-schuetzen.md) | `main` mit einem Ruleset schützen | angenommen | 11.11.2026 |
| [0009](0009-plattformtest-per-knopfdruck.md) | Windows und macOS vor Abgaben per Knopfdruck in der Pipeline prüfen | angenommen | 10.12.2026 |
| [0010](0010-statische-analyse-mit-kleinem-regelwerk.md) | Statische Analyse mit kleinem Regelwerk: Checkstyle und SpotBugs | angenommen | 19.12.2026 |

## Neue ADR anlegen

1. Nächste freie Nummer nehmen, Datei `NNNN-kurzer-titel.md` anlegen.
2. Vorlage unten kopieren und ausfüllen.
3. In die Tabelle oben eintragen.
4. Per Pull Request einreichen; die Diskussion im Review gehört zur
   Entscheidung.

Eine angenommene ADR wird nicht mehr umgeschrieben. Ändert sich die
Entscheidung, entsteht eine neue ADR, und die alte bekommt den Status
„ersetzt durch NNNN“.

## Vorlage

```markdown
# NNNN. Titel als Aussage

- Status: vorgeschlagen | angenommen | abgelehnt | ersetzt durch NNNN
- Datum: TT.MM.JJJJ
- Entschieden von: Gruppe | Rolle

## Kontext

Welche Situation, welches Problem, welche Randbedingungen?

## Entscheidung

Was wir tun.

## Begründung

Warum diese Lösung.

## Betrachtete Alternativen

Was sonst in Frage kam und warum nicht.

## Konsequenzen

Was dadurch leichter wird, was schwerer, was zu beachten ist.
```
