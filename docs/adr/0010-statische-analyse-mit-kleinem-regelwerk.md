# 0010. Statische Analyse mit kleinem Regelwerk: Checkstyle und SpotBugs

- Status: angenommen
- Datum: 19.12.2026
- Entschieden von: Technikverantwortung (Team am 19.12.2026 informiert)

## Kontext

Das Pflichtenheft sieht Checkstyle und SpotBugs als SOLL vor, „sobald im
Konventions-Plugin eingerichtet“ (Kapitel 4.3, SOLL-Teil von NF-09). Der
MUSS-Teil von NF-09, die Javadoc-Prüfung, läuft seit AIP6-18 im Build. Die
statische Analyse wurde bewusst erst in Phase 4 eingeplant: Zuerst sollten die
MUSS-Absicherungen stehen (Pipeline, Branch-Schutz, Tests, Testabdeckung), und
Regeln lassen sich am echten Code besser festlegen.

Die mitgelieferten Regelwerke von Checkstyle (`google_checks`, `sun_checks`)
prüfen vor allem Formatierung und Schreibweise: Einrückung, Zeilenlänge,
Reihenfolge der Imports, Stil der Javadoc und vieles mehr. Im vorhandenen Code
hätte das sehr viele Meldungen ergeben, die keinen Fehler anzeigen. Bei einem
Semesterprojekt mit fünf entwickelnden Personen sollen Prüfungen niemandem
zusätzliche Arbeit machen, ohne einen echten Nutzen zu bringen.

## Entscheidung

- **Checkstyle** mit einem eigenen, kleinen Regelwerk in
  `config/checkstyle/checkstyle.xml`, für Haupt- und Testcode. Enthalten sind
  nur Regeln, die einen echten Fehler verhindern (leerer `catch`-Block, Strings
  mit `==`, `equals` ohne `hashCode`, Durchfallen im `switch`, fehlende
  geschweifte Klammern) oder niemandem Mehraufwand machen (ungenutzte Imports,
  Java-Namenskonventionen).
- **Nicht** geprüft werden Formatierung (übernimmt IntelliJ mit
  `.editorconfig`), Stern-Imports und der Stil der Javadoc (prüft `javadoc`).
- **SpotBugs** meldet nur Befunde hoher Priorität und prüft nur den Hauptcode.
- **Beide sind von Anfang an scharf:** Jeder Verstoß lässt `build` und damit
  die Pipeline scheitern.
- Beide sind im Konventions-Plugin eingerichtet, die Versionen stehen im
  Versionskatalog.

Einzelheiten stehen in [`devops.md`, Abschnitt 4.9](../devops.md#49-javadoc-und-statische-analyse).

## Begründung

- Jede Regel hat einen konkreten Zweck. Wer im Review oder in der Präsentation
  fragt, warum eine Regel existiert, bekommt eine Antwort, die nicht „Stil“
  lautet.
- Beim Einrichten fand Checkstyle im ganzen Projekt einen Verstoß (einen
  ungenutzten Import), auf den damals offenen Branches keinen weiteren.
  SpotBugs fand im Hauptcode nichts. Niemand im Team muss deshalb anders
  schreiben als bisher.
- Weil es kaum Befunde gab, bringt eine Phase „nur Bericht“ nichts. Berichte,
  die den Build nicht scheitern lassen, werden erfahrungsgemäß nicht gelesen.
  Scharf von Anfang an heißt: Neue Fehler fallen im Pull Request auf, der sie
  bringt.
- Stern-Imports erzeugt IntelliJ ab fünf Imports aus einem Paket selbst. Eine
  Regel dagegen würde gegen das Werkzeug des Teams arbeiten und für jede Person
  eine Einstellung verlangen.
- „Immer geschweifte Klammern“ ist eigentlich eine Stilregel, verhindert aber
  einen bekannten Fehler: Eine später unter einem `if` ohne Klammern ergänzte
  Zeile läuft immer, obwohl die Einrückung etwas anderes zeigt. Im Code gab es
  keinen Verstoß, die Regel kostet also nichts.
- SpotBugs prüft die Tests nicht, weil Tests absichtlich Dinge tun, die als
  Fehlermuster gelten. Der einzige Befund beim Einrichten war so ein Fall: ein
  `Random` mit festem Seed, das in einem Test nur einmal benutzt wird, um die
  Zahl verbrauchter Zufallswerte zu vergleichen. Eine Ausnahmeliste dafür
  müsste laufend gepflegt werden, ohne dass sie Fehler findet.
- Hohe Priorität bei SpotBugs zeigt fast nur echte Fehlerquellen. Niedrigere
  Stufen bringen deutlich mehr Fehlalarme.

## Betrachtete Alternativen

- **`google_checks` (mit vier Leerzeichen Einrückung angepasst):** verbreitet,
  prüft aber überwiegend Formatierung und Javadoc-Stil; viele Meldungen ohne
  Fehlerbezug, Konflikt mit den Stern-Imports von IntelliJ.
- **`sun_checks`:** noch strenger, z. B. `final` für alle Parameter und keine
  „magischen Zahlen“; für dieses Projekt unverhältnismäßig.
- **Zuerst nur Berichte (`ignoreFailures`), später scharf:** sinnvoll bei
  vielen Altbefunden. Bei einem bzw. null Befunden nur ein Umweg.
- **SpotBugs auch für Tests, mit Ausnahmedatei:** mehr Pflegeaufwand für
  Fehlalarme, kaum Nutzen.
- **Checker Framework:** stärkere Garantien (z. B. keine NullPointerException),
  verlangt aber Annotationen im ganzen Code und erzeugt mit JavaFX und Jackson
  viele Meldungen. Für ein Semesterprojekt zu aufwendig, nicht im Pflichtenheft.

## Konsequenzen

- Ein Verstoß gegen eine Regel macht den Build rot, lokal wie in der Pipeline.
  Die Meldung nennt Datei, Zeile und Regel, die Berichte liegen auch im
  Artefakt `testberichte` (`devops.md`, 5.3).
- Das Team hatte bis 27.12.2026 Zeit für Einwände. Wird eine Regel später
  geändert oder entfernt, geschieht das per Pull Request in
  `config/checkstyle/checkstyle.xml` und wird in `devops.md`, Abschnitt 8,
  vermerkt.
- Fehlerklassen außerhalb dieser Regeln findet weiterhin nur das Review.
