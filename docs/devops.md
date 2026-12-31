# Betriebshandbuch: Repository, Build und Auslieferung

Dieses Dokument beschreibt, **wie** Repository, Build und Auslieferung des
Projekts eingerichtet sind, einschließlich allem, was nur in
Weboberflächen geklickt wurde und deshalb im Code nicht sichtbar ist.

**Warum** etwas so entschieden wurde, steht in den
[Architekturentscheidungen (ADRs)](adr/README.md). Dieses Handbuch verweist
an den passenden Stellen darauf.

Verantwortlich: Technikverantwortung / DevOps (Manuel Junker).
Jede Änderung an Repository, Build oder Pipeline wird im selben Pull Request
hier nachgetragen, Abschnitt 8 hält sie chronologisch fest.

## Inhalt

1. [GitHub-Organisation und Rechte](#1-github-organisation-und-rechte)
2. [Repository-Einstellungen](#2-repository-einstellungen)
3. [Arbeitsablauf](#3-arbeitsablauf)
4. [Build](#4-build)
5. [Pipeline](#5-pipeline)
6. [Branch-Schutz](#6-branch-schutz)
7. [Releases und Tags](#7-releases-und-tags)
8. [Änderungsprotokoll](#8-änderungsprotokoll)

## 1. GitHub-Organisation und Rechte

| Was | Einstellung |
|---|---|
| Organisation | `mci-dibse-labyrinth-ws26` (kostenloser Plan) |
| Repository | `labyrinth`, **öffentlich** |
| Owner | Technikverantwortung, Qualitätsmanagement |
| Team `entwickler` | alle Gruppenmitglieder, Recht **Write** auf `labyrinth` |
| Third-party access | eingeschränkt; freigegeben ist die JetBrains-App (IntelliJ) |
| GitHub-Apps | „GitHub for Atlassian“ (Jira), Zugriff nur auf `labyrinth` (Abschnitt 3.1) |

**Warum eine Organisation?** Das Repository gehört nicht einer Person. Rechte
werden einmal über das Team vergeben statt pro Person.

**Warum öffentlich?** Im kostenlosen Plan gibt es Branch-Schutz und
`CODEOWNERS` für Organisationen nur bei öffentlichen Repositories. Daraus folgt eine harte Regel: **Niemals Zugangsdaten
committen.**

**Third-party access:** Die Organisation blockiert fremde OAuth-Apps, bis ein
Owner sie freigibt. Ohne Freigabe scheitert der erste Push aus IntelliJ mit
`403`. Freigegeben unter *Organization Settings → Third-party access → OAuth
application policy*. Wer eine andere App nutzt, schickt beim ersten Zugriff
automatisch eine Anfrage, die dort bestätigt wird.

## 2. Repository-Einstellungen

Unter *Settings → General* des Repositories:

| Einstellung | Wert | Grund |
|---|---|---|
| Issues | **aus** | Einziger Tracker ist Jira; zwei Tracker laufen auseinander |
| Allow merge commits | aus | |
| Allow squash merging | **an** | Ein Commit pro abgeschlossener Aufgabe auf `main` |
| Default commit message (Squash) | „Pull request title and commit details“ | Der PR-Titel wird zur Commit-Nachricht auf `main` |
| Allow rebase merging | aus | |
| Automatically delete head branches | **an** | Keine Sammlung toter Branches |

Dazu kommen Dateien im Repository, die für alle gleich gelten:

| Datei | Zweck |
|---|---|
| `.gitignore` | Build-Ergebnisse, IDE-Ordner, Spielprotokolle (`logs/`) und lokale Konfiguration (`server.properties`) bleiben draußen |
| `.gitattributes` | Zeilenenden: LF im Repository, CRLF nur für Windows-Skripte (`*.bat`) |
| `.editorconfig` | UTF-8, LF, 4 Leerzeichen (Markdown/YAML/JSON: 2), unabhängig von der IDE |
| `.github/pull_request_template.md` | Vorlage für jeden Pull Request: Was, Warum, Jira, Checkliste nach der Definition of Done |

## 3. Arbeitsablauf

Der vollständige Ablauf steht in [`CONTRIBUTING.md`](../CONTRIBUTING.md), die
Einrichtung eines Rechners in
[`entwicklungsumgebung.md`](entwicklungsumgebung.md). Kurzfassung:

```mermaid
flowchart LR
  A[main aktualisieren] --> B[Branch anlegen]
  B --> C[committen]
  C --> D[pushen]
  D --> E[Pull Request]
  E --> F{Build grün?}
  F -- nein --> C
  F -- ja --> G[Review]
  G -- Änderungen --> C
  G -- freigegeben --> H[Squash-Merge]
```

- Branch-Namen: `<typ>/<JIRA-KEY>-<kurzbeschreibung>`
- Commit-Nachrichten und **PR-Titel**: `<typ>(<JIRA-KEY>): <beschreibung>`,
  englisch (Conventional Commits). Der PR-Titel wird beim Squash-Merge zum
  einzigen Commit auf `main`.
- Doku wird im selben Pull Request angepasst wie der Code.

### 3.1 Jira-Anbindung

Aufgaben liegen in Jira, Code in GitHub. Verknüpft sind beide über die App
**„GitHub for Atlassian“** ([ADR 0006](adr/0006-jira-ueber-ticket-key-verknuepfen.md)).

| Was | Wert |
|---|---|
| Jira-Projekt-Key | **`AIP6`** (Tickets `AIP6-1`, `AIP6-2`, …) |
| Verbindung | App „GitHub for Atlassian“ in Jira, Organisation `mci-dibse-labyrinth-ws26` |
| Repository-Zugriff der App | nur `labyrinth` („Only select repositories“) |
| Smart Commits | **nicht genutzt** |
| Eingerichtet | 25.10.2026 |

**So funktioniert die Verknüpfung:** Steht ein Ticket-Key im Branch-Namen, in
einer Commit-Nachricht oder im PR-Titel, zeigt Jira Branch, Commit und Pull
Request im Ticket rechts unter **„Development“**. Der Key muss genau so
geschrieben sein wie in Jira: Großbuchstaben, Bindestrich, Nummer.

**Smart Commits** (Tickets per Commit-Nachricht verschieben oder kommentieren)
nutzen wir nicht. Den Status eines Tickets ändert man in Jira.

**Wer kann die Verbindung ändern?** Dafür braucht es beide Seiten: Admin-Rechte
in Jira und Owner-Rechte in der GitHub-Organisation. Die Einstellungen der App
auf GitHub-Seite liegen unter *Organization Settings → GitHub Apps → GitHub for
Atlassian → Configure*.

**Wenn im Ticket nichts erscheint:** Key prüfen (Schreibweise), ein paar
Minuten warten, in Jira unter *Apps → GitHub* nachsehen, ob die Synchronisierung
noch läuft.

## 4. Build

### 4.1 Überblick

| Was | Wert |
|---|---|
| Build-Werkzeug | Gradle **9.8.0**, über den Wrapper ([ADR 0003](adr/0003-gradle-als-build-werkzeug.md)) |
| Build-Skripte | Kotlin-DSL (`*.gradle.kts`) |
| Projektversion | **0.1.0** nach Semantic Versioning, in `gradle.properties` (4.6) |
| Java | **21**, über die Gradle-Toolchain ([ADR 0004](adr/0004-jdk-21-temurin.md)) |
| Tests | JUnit **6** (Jupiter) |
| Javadoc | Pflicht für öffentliche Klassen und Methoden, geprüft bei jedem `build` (4.9) |
| Statische Analyse | Checkstyle (kleines Regelwerk) und SpotBugs (nur hohe Priorität), geprüft bei jedem `build` (4.9) |
| Oberfläche | JavaFX **21**, in Server und Client |
| Struktur | ein Repository, vier Module ([ADR 0002](adr/0002-ein-repository-mit-modulen.md), [ADR 0005](adr/0005-kein-eigener-verzeichnisserver.md)) |

Kernidee: **Niemand muss Gradle oder ein bestimmtes Java installieren**, und
alle bauen trotzdem mit denselben Versionen, lokal wie in der Pipeline.

### 4.2 Verzeichnisstruktur

```
labyrinth/
├── settings.gradle.kts             Projektname, Module, Repositories, JDK-Download
├── gradle.properties               Projektversion
├── gradlew, gradlew.bat            Wrapper-Startskripte (macOS/Linux, Windows)
├── gradle/
│   ├── libs.versions.toml          Versionskatalog: alle Versionen an einer Stelle
│   └── wrapper/                    Wrapper-Programm und Gradle-Version
├── buildSrc/                       gemeinsame Build-Logik
│   ├── build.gradle.kts
│   ├── settings.gradle.kts         macht den Versionskatalog in buildSrc verfügbar
│   └── src/main/kotlin/
│       └── labyrinth.java-conventions.gradle.kts
├── protocol/   core/   server/   client-desktop/
│   ├── build.gradle.kts            je Modul: was es ist und was es benutzt
│   └── src/main/java, src/test/java
└── docs/
```

### 4.3 Gradle Wrapper

Der Wrapper besteht aus `gradlew`, `gradlew.bat` und `gradle/wrapper/`. In
`gradle/wrapper/gradle-wrapper.properties` steht die Gradle-Version. Beim
ersten Aufruf lädt der Wrapper genau diese Version herunter und legt sie im
Benutzerordner ab (`~/.gradle/wrapper/dists`).

Besonderheiten:

- `gradle-wrapper.jar` ist die einzige `.jar`-Datei im Repository. Die
  `.gitignore` nimmt sie mit `!gradle/wrapper/gradle-wrapper.jar` ausdrücklich
  aus.
- `gradlew` ist in Git als **ausführbar** gespeichert (Dateimodus `100755`),
  sonst könnten macOS- und Linux-Nutzer es nicht starten. Windows kennt dieses
  Merkmal nicht; gesetzt wurde es mit `git add --chmod=+x gradlew`.
- `.gitattributes` sorgt dafür, dass `gradlew` LF- und `gradlew.bat`
  CRLF-Zeilenenden behält.

Der Wrapper wurde einmalig mit einer heruntergeladenen Gradle-Distribution
erzeugt (`gradle wrapper`). Seitdem ist keine Gradle-Installation mehr nötig.

### 4.4 Module und Abhängigkeiten

```mermaid
flowchart TD
  client[client-desktop] --> core
  client --> protocol
  server --> core
  server --> protocol
```

| Modul | Art | Inhalt |
|---|---|---|
| `protocol` | Bibliothek | Nachrichtenklassen und JSON-Serialisierung |
| `core` | Bibliothek | Spielmodell und Spielregeln |
| `server` | Anwendung | Spielserver mit JavaFX-Oberfläche, auch ohne Fenster startbar (4.10) |
| `client-desktop` | Anwendung | JavaFX-Client mit KI |

Der **Verzeichnisserver** ist kein Modul: Alle Gruppen nutzen einen gemeinsamen, der außerhalb dieses Repositories entsteht ([ADR 0005](adr/0005-kein-eigener-verzeichnisserver.md)). `server` meldet sich dort an, `client-desktop` holt dort die Serverliste; die dafür nötigen Nachrichten gehören in `protocol`.

Regeln:

- Module werden in `settings.gradle.kts` (Hauptordner) mit `include(...)`
  aufgenommen.
- Eine Abhängigkeit zwischen Modulen ist eine Zeile in der `build.gradle.kts`
  des benutzenden Moduls: `implementation(project(":core"))`. Was dort nicht
  steht, kann ein Modul nicht benutzen; der Compiler meldet einen Fehler.
- `core` und `protocol` hängen bewusst **nicht** voneinander ab. Das Protokoll
  wird gruppenübergreifend abgestimmt (Lastenheft, Abschnitt 5) und soll nicht
  an internen Klassen hängen. Server und Client übersetzen zwischen beiden.
- `client-desktop` kennt `server` nicht und umgekehrt.
- `protocol` gibt Jackson mit `api(...)` weiter (Plugin `java-library`, seit
  AIP6-33). Grund: Die Records in `protocol` tragen Jackson-Annotationen
  (`@JsonTypeInfo`, `@JsonProperty` …). Ohne Jackson auf dem Klassenpfad
  scheitert `javadoc` in `server` und `client-desktop` (Javadoc-Prüfung, 4.9).
  Auch Annotationen in öffentlichen Typen gehören also zur Schnittstelle eines
  Moduls.
- Jackson ist dadurch in `server` und `client-desktop` sichtbar, wird aber nur
  in `protocol` verwendet: JSON läuft ausschließlich über den `MessageCodec`,
  der nur eigene Exceptions wirft. Server und Client importieren kein Jackson.
- Anwendungen haben das Gradle-Plugin `application` und damit die Aufgabe
  `run`. Die Startklasse steht in `application { mainClass = ... }`.
- Paketnamen: `edu.mci.labyrinth.<modul>` (abgeleitet von der Domain
  `mci.edu`).

### 4.5 Gemeinsame Konfiguration (Konventions-Plugin)

Was für alle Java-Module gleich ist, steht einmal in
`buildSrc/src/main/kotlin/labyrinth.java-conventions.gradle.kts`:

```kotlin
plugins {
    java
    jacoco
    checkstyle
    id("com.github.spotbugs")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

testing {
    suites.named<JvmTestSuite>("test") {
        useJUnitJupiter(libs.findVersion("junit").get().requiredVersion)
    }
}
```

Am Ende der Datei stehen zusätzlich die Testabdeckung mit JaCoCo (Abschnitt 4.8),
die Javadoc-Prüfung und die statische Analyse (Abschnitt 4.9).

Jedes Modul übernimmt das mit einer Zeile:

```kotlin
plugins {
    id("labyrinth.java-conventions")
}
```

`buildSrc` ist ein Sonderordner: Gradle baut ihn vor allem anderen und stellt
die Plugins darin allen Build-Skripten zur Verfügung. Der Dateiname ohne
`.gradle.kts` ist die Plugin-ID.

Hinweis zur Zeile `val libs = ...`: In normalen Build-Skripten heißt der
Versionskatalog einfach `libs`. In Plugins unter `buildSrc` muss man ihn so
anfordern. Damit `buildSrc` den Katalog überhaupt kennt, verweist
`buildSrc/settings.gradle.kts` auf `../gradle/libs.versions.toml`.

Externe Gradle-Plugins, die das Konventions-Plugin anwendet (bisher nur
SpotBugs), stehen als Abhängigkeit in `buildSrc/build.gradle.kts`
(`implementation(libs.spotbugs.gradle.plugin)`), ihre Version im
Versionskatalog. Checkstyle und JaCoCo bringt Gradle selbst mit.

### 4.6 Versionskatalog

`gradle/libs.versions.toml` ist die **einzige** Stelle, an der Versionen von
Bibliotheken und Plugins stehen:

| Eintrag | Version | Wofür |
|---|---|---|
| `junit` | 6.1.3 | Tests |
| `javafx` | 21.0.12 | Oberfläche von Server und Client |
| Plugin `org.openjfx.javafxplugin` | 0.1.0 | bindet JavaFX passend zum Betriebssystem ein |
| `checkstyle` | 14.4.0 | Checkstyle (4.9) |
| `spotbugs` | 4.10.5 | SpotBugs (4.9) |
| `spotbugs-plugin` | 6.5.15 | Gradle-Plugin `com.github.spotbugs`, eingebunden über `buildSrc` (4.5) |

Zusätzlich, außerhalb des Katalogs:

| Was | Version | Wo |
|---|---|---|
| Gradle | 9.8.0 | `gradle/wrapper/gradle-wrapper.properties` |
| Plugin `foojay-resolver-convention` | 1.0.0 | `settings.gradle.kts` (Settings-Plugins können den Katalog nicht nutzen) |
| Projektversion | 0.1.0 | `gradle.properties` |

**Projektversion:** `version=0.1.0` in `gradle.properties` gilt für alle
Module und folgt Semantic Versioning (Pflichtenheft 12.4). Sie steht in den
Dateinamen der Pakete (`server-0.1.0.zip`) und wird als `serverVersion` in
`SERVER_INFO` gemeldet (A-46; der Build schreibt sie in
`server-version.properties`). Wann sie erhöht wird, steht
in Abschnitt 7.3.

### 4.7 Java-Version und Toolchain

Zwei verschiedene Java-Rollen:

1. **Gradle selbst** läuft auf irgendeinem JDK ab Version 17. In IntelliJ ist
   das die „Gradle JVM“ (Settings → Build Tools → Gradle), im Terminal das JDK
   aus `JAVA_HOME`.
2. **Kompiliert, getestet und gestartet** wird immer mit Java 21. Das legt die
   **Toolchain** im Konventions-Plugin fest, unabhängig davon, womit Gradle
   selbst läuft.

Woher kommt das JDK 21 für die Toolchain? Gradle sucht in dieser Reihenfolge:

1. bereits installierte JDKs (übliche Installationsorte, `JAVA_HOME`, von
   IntelliJ heruntergeladene JDKs in `~/.jdks`)
2. falls keines passt: automatischer Download über den Dienst **foojay**
   (Plugin `foojay-resolver-convention` in `settings.gradle.kts`) nach
   `~/.gradle/jdks`

Beobachtung beim Test auf einem frischen Laptop (08.10.2026): IntelliJ fragt
beim ersten Laden nach einem JDK, um Gradle zu starten. Mit **21 / Eclipse
Temurin** findet Gradle dasselbe JDK auch für die Toolchain; ein zweiter
Download entfällt. Deshalb empfiehlt die Einrichtungsanleitung genau diese
Auswahl.

### 4.8 Tests

- JUnit 6 (Jupiter-API: `@Test`, `assertEquals` …), eingebunden über
  `useJUnitJupiter(...)` im Konventions-Plugin. Gradle fügt die nötigen
  Bibliotheken selbst hinzu.
- Tests liegen in `src/test/java`, im selben Paket wie die getestete Klasse.
- Tests zu einer Anforderung tragen ihre Kennung, z. B. `@Tag("F-237")`
  (Pflichtenheft 12.4, Regeln in [`CONTRIBUTING.md`](../CONTRIBUTING.md)).
- `build` führt alle Tests aus; Testberichte liegen danach unter
  `<modul>/build/reports/tests/test/index.html`.

#### Testabdeckung (JaCoCo)

Nach jedem Testlauf erzeugt JaCoCo je Modul einen Abdeckungsbericht
(Pflichtenheft NF-10, Testplan Abschnitt 5) unter
`<modul>/build/reports/jacoco/test/html/index.html`, dazu eine XML-Fassung
für Werkzeuge. Eingerichtet ist das im Konventions-Plugin (`jacoco`,
`tasks.test` mit `finalizedBy(tasks.jacocoTestReport)`); die JaCoCo-Version
bringt Gradle mit. In der Pipeline landen die Berichte im Artefakt
`testberichte` (5.3).

Im Bericht: grün = von Tests ausgeführt, rot = nie ausgeführt, gelb = nur ein
Teil der Zweige (`if`/`else`) getestet.

Die Mindestwerte aus Testplan 5.1 stehen im jeweiligen Modul im Task
`jacocoTestCoverageVerification`:

| Modul | Regel | Mindestwert |
|---|---|---|
| `core` | Zeilenabdeckung des Moduls | 80 % |
| `core` | Zweigabdeckung der Klassen `RuleValidator*` (V-05 bis V-12, V-15) | 100 % |
| `server` | Zeilenabdeckung des Moduls, ohne `ServerApp`, `ServerWindow` und die FXML-Controller (`server.ui.*Controller`) | 70 % |
| `server` | Zweigabdeckung der Prüfklassen `MessageValidator*` (V-01), `PlayerActiveValidator*` (V-02), `ActiveTurnValidator*` (V-03), `TurnPhaseValidator*` (V-04), `StartGameAdminValidator*` (V-13), `StartGamePlayerCountValidator*` (V-14), `LoginValidator*` (V-16), `MessageRateLimiter*` (V-17) | 100 % |
| `protocol`, `client-desktop` | keine | – |

- Gemessen wird nur vorhandener Code. Eine Regel für Klassen, die es noch nicht
  gibt, prüft nichts; offene Tickets lassen also keinen Build scheitern.
- Startklasse, JavaFX-Fenster und FXML-Controller des Servers
  (`server.ui.*Controller`, seit AIP6-36) sind von Bericht und Prüfung
  ausgenommen (Testplan 5.2), über `classDirectories` für alle Tasks vom Typ
  `JacocoReportBase` in `server/build.gradle.kts`. Die Logik dahinter liegt in
  ViewModels und Konfigurationsklassen und wird mitgemessen.
- Prüfklassen im Server (AIP6-65, AIP6-69): Eingetragen sind alle
  Prüfklassen, die der Server selbst hat: V-01, V-16 und V-17 aus AIP6-33,
  V-13 und V-14 aus AIP6-34, V-02 bis V-04 aus AIP6-35 (Pakete `server.net`,
  `server.lobby`, `server.game`). Wie in `core` steht am Ende jedes Namens
  ein `*`, damit innere Klassen mitgeprüft werden. Weil eine Regel für eine
  nicht vorhandene Klasse nichts prüft, fällt ein Tippfehler im Namen nicht
  auf: Kommt eine Prüfklasse dazu oder wird eine umbenannt, die Liste in
  `server/build.gradle.kts` mit anpassen.
- **Seit 27.11.2026 scharf (AIP6-67):** `jacocoTestCoverageVerification` hängt
  im Konventions-Plugin an `check`. Damit scheitert `build`, lokal wie in der
  Pipeline, sobald ein Modul einen Mindestwert unterschreitet, und zwar im
  Pull Request, der den ungetesteten Code bringt. Neue Klassen im `server`
  müssen deshalb gleich mit Tests kommen. Zum Zeitpunkt des Scharfschaltens:
  `core` ca. 92 % Zeilen, `RuleValidator` 100 % Zweige; im `server` wurde noch
  nichts gemessen, weil `ServerApp` und `ServerWindow` ausgenommen sind.

### 4.9 Javadoc und statische Analyse

#### Javadoc-Prüfung

Das Pflichtenheft verlangt Javadoc für alle öffentlichen Klassen und Methoden,
nachgewiesen in der Pipeline (NF-09). Umgesetzt am Ende des
Konventions-Plugins:

```kotlin
tasks.javadoc {
    val javadocOptions = options as StandardJavadocDocletOptions
    javadocOptions.addBooleanOption("Xdoclint:all", true)
    javadocOptions.addBooleanOption("Werror", true)
}

tasks.check {
    dependsOn(tasks.javadoc)
}
```

- `-Xdoclint:all`: javadoc prüft fehlende Kommentare, fehlende `@param` und
  `@return`, fehlerhaftes HTML und ungültige Verweise.
- `-Werror`: Jede Warnung lässt die Aufgabe `javadoc` scheitern.
- `check` hängt von `javadoc` ab. Damit führen `build` und die Pipeline die
  Prüfung aus; `test` allein nicht.

Geprüft wird nur der Hauptcode (`src/main/java`), und dort nur öffentliche und
geschützte Klassen und Methoden. Methoden mit `@Override` erben die
Beschreibung. Ob die Javadoc englisch ist (NF-13), prüft der Build nicht; das
gehört ins Review. Regeln für das Team: [`CONTRIBUTING.md`](../CONTRIBUTING.md).

Eine Meldung sieht so aus (lokal in der Sprache des installierten Java):

```
ServerApp.java:17: warning: no comment
error: warnings found and -Werror specified
```

Die erzeugte Dokumentation liegt unter
`<modul>/build/docs/javadoc/index.html`.

#### Statische Analyse (Checkstyle, SpotBugs)

Zusätzlich prüft der Build den Code auf typische Programmierfehler
(Pflichtenheft 4.3 und NF-09, jeweils SOLL; AIP6-59,
[ADR 0010](adr/0010-statische-analyse-mit-kleinem-regelwerk.md)). Bewusst
klein gehalten: nur Regeln, die einen echten Fehler verhindern oder niemandem
Mehraufwand machen. Eingerichtet am Ende des Konventions-Plugins.

| Werkzeug | Prüft | Einstellung | Geprüft wird |
|---|---|---|---|
| Checkstyle | den Quelltext | Regeln in `config/checkstyle/checkstyle.xml` (Standardort, den Gradle selbst findet) | Haupt- und Testcode (`checkstyleMain`, `checkstyleTest`) |
| SpotBugs | den übersetzten Code auf bekannte Fehlermuster | nur Befunde hoher Priorität (`reportLevel = Confidence.HIGH`) | nur Hauptcode (`spotbugsMain`); `spotbugsTest` ist abgeschaltet |

Die Checkstyle-Regeln:

| Regel | Verhindert |
|---|---|
| `EmptyCatchBlock` | leere `catch`-Blöcke, die Fehler verschlucken |
| `StringLiteralEquality` | Strings mit `==` statt `equals` vergleichen |
| `EqualsHashCode` | `equals` ohne passendes `hashCode`; Objekte verhalten sich sonst in `HashMap` und `HashSet` falsch |
| `FallThrough` | versehentliches Durchfallen in den nächsten `case` |
| `NeedBraces` | `if`, `for`, `while` ohne geschweifte Klammern; eine später ergänzte, eingerückte Zeile liefe sonst immer |
| `UnusedImports` | ungenutzte Imports |
| `PackageName`, `TypeName`, `MethodName`, `MemberName`, `ParameterName`, `LocalVariableName`, `ConstantName` | Abweichungen von den üblichen Java-Namen (Klassen `PascalCase`, Methoden und Variablen `camelCase`, Konstanten `UPPER_CASE`) |

Bewusst **nicht** geprüft:

- **Formatierung** (Einrückung, Leerzeichen, Zeilenlänge): übernimmt IntelliJ
  zusammen mit `.editorconfig`.
- **Stern-Imports:** IntelliJ fasst ab fünf Imports aus einem Paket selbst zu
  `*` zusammen. Die Regel würde gegen das Werkzeug arbeiten.
- **Javadoc-Stil:** prüft schon `javadoc` (oben).

Weitere Punkte:

- **Scharf von Anfang an:** Beide Plugins hängen ihre Aufgaben selbst an
  `check`. Jeder Verstoß lässt `check` und damit `build` scheitern, lokal wie
  in der Pipeline.
- **Berichte:** `<modul>/build/reports/checkstyle/main.html` und `test.html`,
  `<modul>/build/reports/spotbugs/main.html`. Checkstyle-Verstöße stehen
  zusätzlich mit Datei und Zeile in der Konsole; bei SpotBugs steht dort nur
  die Zahl der Befunde und der Pfad zum Bericht. In der Pipeline liegen die
  Berichte im Artefakt `testberichte` (5.3).
- **Warum SpotBugs die Tests nicht prüft:** Tests machen absichtlich Dinge, die
  SpotBugs bemängelt. Der einzige Befund beim Einrichten war ein `Random` mit
  festem Seed in `FixedTileLayoutTest`, das nur einmal benutzt wird, um die
  Zahl der verbrauchten Zufallswerte zu vergleichen. Checkstyle prüft die Tests
  weiterhin.
- **Stand beim Einrichten (19.12.2026):** Checkstyle fand einen Verstoß
  (ungenutzter Import in `ServerSettingsTest`, behoben), auf den damals offenen
  Branches von AIP6-38 und AIP6-39 keine weiteren. SpotBugs fand im Hauptcode
  nichts.
- **Eine Regel passt nicht?** Nicht im Code umgehen, sondern im Team ansprechen.
  Geändert wird das Regelwerk in `config/checkstyle/checkstyle.xml` per Pull
  Request.
- **Optional in IntelliJ:** Das Plugin *CheckStyle-IDEA* zeigt Verstöße schon
  beim Schreiben. Settings → Plugins → „CheckStyle-IDEA“ installieren; unter
  Settings → Tools → Checkstyle die Checkstyle-Version aus dem Versionskatalog
  wählen, bei *Configuration File* mit `+` die Datei
  `config/checkstyle/checkstyle.xml` hinzufügen und das Häkchen setzen.

### 4.10 JavaFX

JavaFX ist seit Java 11 nicht mehr im JDK enthalten. Das Plugin
`org.openjfx.javafxplugin` lädt die passende Variante für das jeweilige
Betriebssystem (Windows, macOS Intel/Apple Silicon, Linux) und sorgt dafür,
dass `run` die Anwendung korrekt startet. Server und Client binden es gleich
ein, in `server/build.gradle.kts` und `client-desktop/build.gradle.kts`:

```kotlin
javafx {
    version = libs.versions.javafx.get()
    modules("javafx.controls", "javafx.fxml")
}
```

Beide Oberflächen bestehen aus FXML-Ansichten mit CSS (Client seit AIP6-32,
Server seit AIP6-36), daher `javafx.fxml`. Weitere JavaFX-Module werden in der
`build.gradle.kts` des jeweiligen Moduls ergänzt.

Version 21: JavaFX 25 und neuer benötigen ein neueres JDK als 21.

**Server mit und ohne Fenster:** Startklasse des Servers ist `ServerApp`.
Ohne Parameter öffnet sie das Fenster `ServerWindow` (Pflichtenheft M-01):
zuerst den Einstellungsdialog (F-201, F-202), nach „Starten“ Lobby und
Spielprotokoll. Mit `--headless` läuft der Server ohne Fenster (S-04, F-237);
JavaFX wird dabei gar nicht gestartet. Das braucht man auf Rechnern ohne
Bildschirm, etwa für Integrationstests.

**Einstellungen in `server.properties`:** Der Dialog speichert seine Werte in
`server.properties` im Arbeitsverzeichnis (bei `:server:run` also im Ordner
`server/`) und füllt sich beim nächsten Start damit (Pflichtenheft 12.4). Der
Server ohne Fenster liest dieselbe Datei. Fehlt sie, gelten die Standardwerte
aus Pflichtenheft 6.6; ein ungültiger Wert in der Datei wird durch seinen
Standardwert ersetzt und als WARN protokolliert, der Server startet trotzdem.
Die Datei ist lokal und steht in `.gitignore`.

**Host-Adresse (AIP6-74):** Das Feld „Host-Adresse“ im Dialog legt fest, welche
Adresse das Verzeichnis an Clients weitergibt (A-45). Vorbelegt ist die erste
nicht-lokale IPv4-Adresse des Rechners. Eine eigene Adresse steht als
`server.host` in `server.properties`. Bleibt die Vorgabe unverändert oder das
Feld leer, wird `server.host` leer gespeichert und die Adresse bei jedem Start
neu ermittelt; so stimmt sie auch nach einem Netzwechsel.

**Verzeichnisserver (AIP6-37):** Zusätzlich zu den Werten aus dem Dialog
liest der Server aus `server.properties` den Team-Key `directory.apiKey`. Er
wird von Hand eingetragen, nie im Dialog angezeigt und beim Speichern des
Dialogs nicht überschrieben. Ohne Team-Key läuft der Server ohne Verzeichnis.
Der Client nimmt die Verzeichnisadresse über `--directory=URL`, sonst die zuletzt
verwendete, sonst `http://localhost:8080`; auf dem Bildschirm „Server wählen“
lässt sie sich ändern. Tests nutzen einen Ersatz-Verzeichnisserver im
Testcode und nie den echten Key.

**Einstellungen des Clients in `client.properties` (AIP6-38):** Der Client
speichert die Verzeichnisadresse und den zuletzt verwendeten Benutzernamen in
`client.properties` im Arbeitsverzeichnis (bei `:client-desktop:run` also im
Ordner `client-desktop/`) und füllt beides beim nächsten Start vor
(Pflichtenheft 12.4). Die Datei ist lokal und steht in `.gitignore`.

**Spielprotokoll im Fenster:** Ein eigener Logback-Appender
(`server.log.GameLogAppender`, eingetragen in `server/src/main/resources/logback.xml`)
zeigt alles ab INFO im Serverfenster (M-07, F-232). Weil der Appender
Logback-Klassen erweitert, ist `logback-classic` im Server `implementation`
statt nur `runtimeOnly`. Die Protokolldatei je Partie folgt mit AIP6-47.

### 4.11 Wichtige Befehle

| Befehl (Windows; macOS/Linux: `./gradlew`) | Wirkung |
|---|---|
| `.\gradlew.bat build` | alles kompilieren, testen, Javadoc und statische Analyse prüfen, paketieren |
| `.\gradlew.bat build --continue` | wie `build`, zeigt aber die Fehler aller Module auf einmal |
| `.\gradlew.bat test` | nur Tests, danach Abdeckungsbericht je Modul (4.8) |
| `.\gradlew.bat jacocoTestCoverageVerification` | nur die Mindestwerte der Testabdeckung prüfen; läuft auch in `build` mit (4.8) |
| `.\gradlew.bat javadoc` | nur Javadoc erzeugen und prüfen |
| `.\gradlew.bat checkstyleMain checkstyleTest` | nur Checkstyle; läuft auch in `build` mit (4.9) |
| `.\gradlew.bat spotbugsMain` | nur SpotBugs; läuft auch in `build` mit (4.9) |
| `.\gradlew.bat :server:run` | Spielserver mit Fenster starten |
| `.\gradlew.bat :server:run --args="--headless"` | Spielserver ohne Fenster starten |
| `.\gradlew.bat :client-desktop:run` | Desktop-Client starten |
| `.\gradlew.bat clean` | Build-Ergebnisse löschen |
| `.\gradlew.bat build --warning-mode all` | Build mit allen Hinweisen auf veraltete Funktionen |

**Neue Bibliothek einbinden** (Beispiel, Namen und Version anpassen):

```toml
# gradle/libs.versions.toml
[versions]
gson = "x.y.z"

[libraries]
gson = { module = "com.google.code.gson:gson", version.ref = "gson" }
```

```kotlin
// <modul>/build.gradle.kts
dependencies {
    implementation(libs.gson)
}
```

**Neues Modul anlegen:** Ordner mit `build.gradle.kts` anlegen
(`plugins { id("labyrinth.java-conventions") }`), in `settings.gradle.kts`
unter `include(...)` ergänzen, Gradle in IntelliJ neu laden.

**Gradle aktualisieren:**

```powershell
.\gradlew.bat wrapper --gradle-version <neue-version>
```

Danach einmal bauen und alle geänderten Dateien unter `gradle/wrapper/` sowie
`gradlew`, `gradlew.bat` committen.

### 4.12 Bekannte Probleme

| Problem | Auswirkung | Umgang |
|---|---|---|
| Das JavaFX-Plugin 0.1.0 (letzte Version, September 2023) nutzt beim Start von Server und Client eine veraltete Gradle-Funktion („Invocation of Task.extensions at execution time“). Gradle meldet: „Deprecated Gradle features were used …, making it incompatible with Gradle 10.“ | Nur `:server:run` und `:client-desktop:run`. Build und Tests sind nicht betroffen. Funktioniert bis einschließlich Gradle 9. | Beobachten. Vor einem Wechsel auf Gradle 10 prüfen, ob es eine neue Plugin-Version gibt; sonst JavaFX ohne Plugin einbinden. |
| Gradle empfiehlt bei jedem Build den „Configuration Cache“. | keine | Später prüfen und ggf. aktivieren. |

## 5. Pipeline

GitHub Actions baut und testet das Projekt automatisch auf einem frischen
Linux-Rechner ([ADR 0007](adr/0007-ci-mit-github-actions.md)). Damit läuft der
Build regelmäßig auf drei Betriebssystemen: Windows und macOS im Team, Linux in
der Pipeline. Vor Abgaben kommt ein Plattformtest unter Windows und macOS dazu
(5.8, [ADR 0009](adr/0009-plattformtest-per-knopfdruck.md)).

### 5.1 Überblick

| Was | Wert |
|---|---|
| Datei | `.github/workflows/build.yml` |
| Dienst | GitHub Actions mit von GitHub bereitgestellten Rechnern (für öffentliche Repositories kostenlos) |
| Rechner | `ubuntu-latest`, für jeden Lauf neu aufgesetzt und danach gelöscht |
| Java | 21, Eclipse Temurin ([ADR 0004](adr/0004-jdk-21-temurin.md)) |
| Befehl | `./gradlew build`: kompilieren, alle Tests, Javadoc prüfen, paketieren |
| Name der Prüfung | `build`, Pflicht-Prüfung im Branch-Schutz (Abschnitt 6) |
| Zeitlimit | 15 Minuten |
| Eingerichtet | 26.10.2026 |

### 5.2 Wann sie läuft

| Auslöser | Wann |
|---|---|
| `pull_request` | beim Öffnen eines Pull Requests und bei jedem weiteren Push auf dessen Branch |
| `push` auf `main` | nach jedem Merge (direkte Pushes sind gesperrt, Abschnitt 6) |
| `workflow_dispatch` | von Hand: Tab *Actions* → *Build* → *Run workflow* |

Bei einem Pull Request baut die Pipeline nicht den Branch allein, sondern das
Ergebnis nach dem Merge: Branch plus aktueller Stand von `main`. Grün heißt
also: So, wie es jetzt ist, würde `main` nach dem Merge bauen.

Branches ohne Pull Request baut die Pipeline nicht. Sie können `main` nicht
erreichen, und so wird jede Änderung genau einmal gebaut statt doppelt.

**Tipp:** Wer früh Rückmeldung will, öffnet den Pull Request gleich als
Entwurf (*Create draft pull request*). Die Pipeline läuft dann bei jedem Push;
um ein Review wird erst mit *Ready for review* gebeten.

### 5.3 Ablauf

| Schritt | Was passiert |
|---|---|
| Code auschecken | `actions/checkout` holt den zu prüfenden Stand |
| Java 21 (Temurin) einrichten | `actions/setup-java` installiert das JDK. Gradle findet es auch für die Toolchain, ein Download über foojay entfällt |
| Gradle einrichten | `gradle/actions/setup-gradle` stellt den Cache wieder her (5.4) und prüft den Gradle Wrapper (5.5) |
| Bauen und testen | `./gradlew build --continue`: wie lokal, testet aber auch dann alle Module, wenn eines scheitert |
| Berichte hochladen | `actions/upload-artifact` speichert Test-, Abdeckungs- und Analyseberichte (Checkstyle, SpotBugs) aller Module als Artefakt `testberichte`, auch wenn der Lauf rot ist (`if: always()`); 14 Tage aufbewahrt |

**Berichte ansehen:** Im Lauf auf *Summary* klicken, ganz unten unter
*Artifacts* `testberichte` herunterladen, **entpacken** und z. B.
`core/build/reports/jacoco/test/html/index.html` öffnen. Direkt aus der
ZIP-Datei geöffnet fehlen dem Bericht Formatierung und Balken. Fehlt der
JaCoCo-Bericht eines Moduls, sind dort Tests fehlgeschlagen; der Testbericht ist
immer dabei.

Lokal gilt weiterhin: **Vor jedem Commit muss der lokale Build grün sein**
([`CONTRIBUTING.md`](../CONTRIBUTING.md)). Die Pipeline ist die zweite
Sicherung, nicht die erste.

### 5.4 Cache

`setup-gradle` speichert die Gradle-Distribution und heruntergeladene
Bibliotheken zwischen den Läufen im Cache von GitHub Actions. Eingestellt ist
`cache-provider: basic`, die quelloffene Variante (MIT-Lizenz). Die
Standardvariante „enhanced“ ist eine proprietäre Komponente von Gradle mit
eigenen Nutzungsbedingungen ([ADR 0007](adr/0007-ci-mit-github-actions.md)).

- In den Cache schreiben nur Läufe auf `main`. Pull Requests lesen ihn nur.
- Der Schlüssel ergibt sich aus den Build-Dateien (`*.gradle.kts`,
  `gradle-wrapper.properties`, `libs.versions.toml`). Ändert sich eine davon,
  startet der nächste Lauf ohne Cache und lädt alles einmal neu.

### 5.5 Sicherheit

- **Rechte:** `permissions: contents: read`. Das automatische Zugangs-Token der
  Pipeline darf das Repository nur lesen.
- **Wrapper-Prüfung:** `setup-gradle` vergleicht `gradle-wrapper.jar` mit den
  offiziellen Prüfsummen von Gradle. Eine veränderte Datei lässt den Lauf
  scheitern, bevor der Build startet.
- **Keine Geheimnisse:** Die Pipeline braucht keine Zugangsdaten, es sind keine
  *Secrets* hinterlegt.

### 5.6 Wenn die Pipeline rot ist

1. Im Pull Request bei den Prüfungen auf **Details** klicken. Der
   fehlgeschlagene Schritt ist aufgeklappt, die Fehlermeldung steht meist am
   Ende. Welcher Test fehlschlägt, zeigt der Testbericht im Artefakt
   `testberichte` (5.3).
2. Den Fehler lokal nachstellen: `.\gradlew.bat build`. Häufigste Ursachen
   sind Kompilierfehler, fehlgeschlagene Tests, fehlende Javadoc und Verstöße
   gegen Checkstyle oder SpotBugs (Berichte siehe 4.9).
3. Korrigieren, committen, pushen. Die Pipeline läuft automatisch erneut.
4. Baut es lokal, aber nicht in der Pipeline, liegt es meist am
   Betriebssystem: Groß- und Kleinschreibung in Dateinamen (Linux
   unterscheidet sie, Windows nicht), Pfadtrenner, Zeilenenden. Bei einem
   vermutlich zufälligen Fehler hilft **Re-run jobs**.

### 5.7 Wartung

| Action | Version | Zweck |
|---|---|---|
| `actions/checkout` | v7 | Code holen |
| `actions/setup-java` | v5 | JDK installieren |
| `gradle/actions/setup-gradle` | v6 | Cache, Wrapper-Prüfung, Zusammenfassung des Laufs |
| `actions/upload-artifact` | v7 | Test-, Abdeckungs- und Analyseberichte als Artefakt |

- Die Actions sind über ihre Hauptversion eingebunden (`@v7`). Fehlerkorrekturen
  kommen damit automatisch, brechende Änderungen nicht. Eine neue
  Hauptversion wird von Hand eingetragen und in Abschnitt 8 vermerkt.
- Nur Actions von verifizierten Herausgebern verwenden (im GitHub Marketplace
  „Verified creator“, z. B. `actions`, `gradle`), keine Kopien Dritter. Eine
  Action läuft mit Zugriff auf den Code des Repositorys.
- Der Job heißt `build`. Unter diesem Namen ist er die Pflicht-Prüfung im
  Branch-Schutz; wer ihn umbenennt, muss den Branch-Schutz anpassen.
- Dieselben Actions stehen in `build.yml` und `plattformtest.yml` (5.8). Eine
  neue Hauptversion wird in beiden Dateien eingetragen.

### 5.8 Plattformtest (Windows, macOS)

Vor Abgaben baut und testet ein zweiter Workflow das Projekt zusätzlich unter
Windows und macOS ([ADR 0009](adr/0009-plattformtest-per-knopfdruck.md)).
Gestartet wird er von Hand, als Schritt der Checkliste in Abschnitt 7.4.

| Was | Wert |
|---|---|
| Datei | `.github/workflows/plattformtest.yml` |
| Rechner | `windows-latest` und `macos-latest` als Matrix; beide laufen immer zu Ende (`fail-fast: false`) |
| Java, Befehl, Schritte | wie bei `build` (5.1, 5.3) |
| Auslöser | von Hand: Tab *Actions* → *Plattformtest* → *Run workflow*; zusätzlich bei Pull Requests, die `plattformtest.yml` ändern |
| Name der Prüfungen | `Plattformtest (windows-latest)`, `Plattformtest (macos-latest)`; keine Pflicht-Prüfung im Branch-Schutz |
| Berichte | Artefakte `testberichte-windows-latest` und `testberichte-macos-latest`, 14 Tage aufbewahrt |
| Zeitlimit | 20 Minuten je System |
| Eingerichtet | 10.12.2026 |

- *Run workflow* fragt nach dem Branch; vor einer Abgabe ist das `main`. Von
  Hand starten lässt sich ein Workflow erst, wenn er auf `main` liegt. Darum
  läuft er zusätzlich in Pull Requests, die ihn selbst ändern.
- Der Schritt „Bauen und testen“ läuft mit `shell: bash`. Auf Windows wäre
  sonst PowerShell aktiv; so gilt `./gradlew` auf beiden Systemen.
- Rot nur unter Windows oder macOS: Ursachen wie in 5.6, Punkt 4. Den
  fehlgeschlagenen Job erkennt man am Namen in Klammern.

### 5.9 Geplante Erweiterungen

- Optional: GitHub Release je Abgabe-Tag mit den Paketen aus `distZip`
  (Abschnitt 7). Dafür bräuchte der Workflow `contents: write`.

## 6. Branch-Schutz

`main` ist seit dem 11.11.2026 geschützt
([ADR 0008](adr/0008-main-mit-ruleset-schuetzen.md)). Eingerichtet als Ruleset
unter *Settings → Rules → Rulesets*. Alle mit Lesezugriff sehen die Regeln im
Repository unter *Rules*.

| Einstellung | Wert | Wirkung |
|---|---|---|
| Name, Status | `protect-main`, **Active** | Regel greift (*Evaluate* würde nur protokollieren) |
| Target branches | *Default* | gilt für `main`, auch nach einer Umbenennung |
| Restrict deletions | an | `main` kann nicht gelöscht werden |
| Block force pushes | an | der Verlauf kann nicht überschrieben werden |
| Require a pull request before merging | an | kein direkter Push auf `main` |
| → Required approvals | **1** | eine Freigabe durch eine andere Person; die eigene zählt nicht |
| → Dismiss stale approvals | aus | eine Freigabe bleibt bei Nachträgen gültig; die Pipeline läuft trotzdem neu |
| → Require review from Code Owners | aus | kein `CODEOWNERS` (ADR 0008) |
| → Require conversation resolution | an | offene Review-Kommentare blockieren den Merge |
| → Additional approval for Copilot pull requests | an (Voreinstellung) | betrifft nur Pull Requests, die Copilot selbst eröffnet |
| → Allowed merge methods | nur **Squash** | ein Commit pro Pull Request (Abschnitt 2) |
| Require status checks to pass | `build` (*Any source*) | Merge nur bei grüner Pipeline (Abschnitt 5) |
| → Require branches to be up to date | aus | die Pipeline baut ohnehin das Ergebnis nach dem Merge (5.2) |
| Bypass list | *Organization admin*, **For pull requests only** | Notausgang, siehe unten |

Alle übrigen Regeln sind aus.

**Notausgang:** Owner der Organisation (Abschnitt 1) dürfen einen Pull Request
mergen, obwohl Freigabe oder grüne Pipeline fehlen. Direkt auf `main` pushen
können auch sie nicht. Gedacht nur für Notfälle, etwa wenn kurz vor einer
Abgabe niemand für ein Review erreichbar ist oder die Pipeline wegen einer
Störung bei GitHub nicht läuft. Der Grund steht dann im Pull Request.

**Reviews:** Freigeben kann jede Person mit Schreibrecht, also das ganze Team
`entwickler`. Feste Zuständige gibt es nicht; wer einen Pull Request öffnet,
wählt rechts unter *Reviewers* jemanden aus.

**Geprüft** am 11.11.2026: Ein direkter Push auf `main` (auch als Owner) wird
abgelehnt mit `GH013: Repository rule violations`, *Changes must be made
through a pull request* und *Required status check "build" is expected*.

**Ändern** dürfen das Ruleset nur Owner. Jede Änderung kommt hierher und in
Abschnitt 8; eine geänderte Entscheidung bekommt eine neue ADR.

## 7. Releases und Tags

Jede Abgabe oder Vorführung mit lauffähiger Software wird vorher auf Windows,
macOS und Linux geprüft und danach auf `main` mit einem Git-Tag markiert
(Pflichtenheft NF-08, R-06; Testplan 4.4, 7.4). So ist jederzeit
nachvollziehbar, welcher Stand abgegeben oder vorgeführt wurde.

### 7.1 Abgaben mit Tag

| Datum | Anlass | Tag |
|---|---|---|
| 15.12.2026 | Zwischenpräsentation | `abgabe-2026-12-15-zwischenpraesentation` |
| 24.01.2027 | Finale Abgabe | `abgabe-2027-01-24-finale-abgabe` |
| 03.02.2027 | Abschlusspräsentation | `abgabe-2027-02-03-abschlusspraesentation` |

- Die Zwischenpräsentation ist am 15.12.2026; Pflichtenheft v1.2 (12.2) nennt
  noch den 16.12., der Termin wurde von der Lehrveranstaltung korrigiert.
- Reine Dokument-Abgaben (Pflichtenheft 25.10.2026, Testplan 22.11.2026)
  bekommen keinen Tag. Abgabezeitpunkt und Dokument hält das Abgabesystem der
  Lehrveranstaltung fest (Entscheidung 20.11.2026).

### 7.2 Tag-Schema

- Name: `abgabe-JJJJ-MM-TT-<anlass>`, also Datum der Abgabe und Anlass, klein
  geschrieben, ohne Umlaute, mit Bindestrichen.
- Immer als **kommentierter Tag** (`git tag -a`). Er speichert, wer ihn wann
  gesetzt hat, und eine Nachricht mit Anlass und Version.
- Gesetzt auf dem Commit auf `main`, der abgegeben wird. Ein gesetzter Tag
  wird weder verschoben noch gelöscht; wird nach der Abgabe nachgebessert, ist
  das ein neuer Stand.
- Den Tag setzt DevOps.

### 7.3 Projektversion

Die Projektversion in `gradle.properties` (4.6) wird mit jeder Abgabe mit
lauffähiger Software erhöht, nach Semantic Versioning (Pflichtenheft 12.4):

| Abgabe | Version |
|---|---|
| Zwischenpräsentation (Durchstich ohne Boni) | 0.2.0 |
| Finale Abgabe (voller Funktionsumfang) | 1.0.0 |
| Fehlerbehebungen bis zur Abschlusspräsentation | 1.0.1, 1.0.2 … |

Erhöht wird per eigenem Pull Request vor dem Start-Test (7.4, Schritt 2),
damit `serverVersion` in `SERVER_INFO` (A-46) zum abgegebenen Stand passt.

### 7.4 Checkliste vor einer Abgabe

Spätestens am Tag vor der Abgabe, in dieser Reihenfolge:

1. **Stand festlegen.** Alle Pull Requests für die Abgabe sind gemergt. Im
   Team-Chat Bescheid geben, dass bis zum Tag nichts mehr gemergt wird und wer
   welches System testet (Testplan 7.5).
2. **Version erhöhen** (7.3): Pull Request mit dem Titel
   `chore(AIP6-<nr>): bump version to <x.y.z>`.
3. **Pipeline grün:** Der Lauf `build` auf dem letzten Commit von `main` ist
   grün (Abschnitt 5).
4. **Plattformtest starten:** Tab *Actions* → *Plattformtest* →
   *Run workflow* → Branch `main`. Beide Jobs grün (5.8).
5. **Start-Test auf drei Systemen.** Auf jedem System `main` holen
   (`git switch main; git pull`), dann:
   - Server starten: `.\gradlew.bat :server:run` (macOS/Linux: `./gradlew`)
   - in zwei weiteren Terminals je einen Client: `.\gradlew.bat :client-desktop:run`
   - mit beiden Clients anmelden, Partie starten, einen Zug spielen
     (einschieben und ziehen)

   Linux: Wer keinen Linux-Rechner hat, nimmt WSL 2 mit grafischer Oberfläche
   (WSLg, ab Windows 11) oder eine virtuelle Maschine.
6. **Testprotokoll einchecken** nach der Vorlage in
   [`docs/testprotokolle/`](testprotokolle/README.md), per Pull Request
   (Testplan 4.4).
7. **Tag setzen** auf `main` nach dem Merge des Protokolls (Beispiel
   Zwischenpräsentation):

   ```powershell
   git switch main; git pull
   git tag -a abgabe-2026-12-15-zwischenpraesentation -m "Zwischenpräsentation 15.12.2026, Version 0.2.0"
   git push origin abgabe-2026-12-15-zwischenpraesentation
   ```

   Der Merge des Protokolls ändert nur `docs/`; getagt ist also derselbe Code,
   der getestet wurde.
8. **Kontrollieren:** Der Tag steht auf GitHub unter *Tags* und zeigt auf den
   erwarteten Commit.

Schlägt Schritt 3, 4 oder 5 fehl: Bug-Ticket anlegen (Testplan 7.3), beheben,
ab Schritt 3 wiederholen.

## 8. Änderungsprotokoll

| Datum | Änderung | Wo |
|---|---|---|
| 24.09.2026 | Organisation, Team `entwickler`, Repository angelegt; `.gitignore`, `.gitattributes`, `.editorconfig`, `README.md`, `CONTRIBUTING.md` | Commits vor PR #1 |
| 24.09.2026 | Repository-Einstellungen (Abschnitt 2) gesetzt; JetBrains-App freigegeben | GitHub-Oberfläche |
| 24.09.2026 | PR-Vorlage; PR-Titel im Commit-Format | PR #1 |
| 30.09.2026 | Gruppenbeschluss: ein Repository mit Modulen, Gradle, JDK 21 | Besprechung, ADR 0002–0004 |
| 08.10.2026 | Gradle-Grundgerüst: Wrapper 9.8.0, fünf Module, Konventions-Plugin, Versionskatalog, Toolchain Java 21, JUnit 6, JavaFX 21; Einrichtungsanleitung, dieses Handbuch, ADRs 0001–0004 | Branch `chore/gradle-grundgeruest` |
| 08.10.2026 | README: Schnellstart, Befehle, Abschnitt Mitarbeiten | direkt auf main |
| 11.10.2026 | Modul `directory-server` entfernt; gemeinsamer Verzeichnisserver für alle Gruppen (ADR 0005) | direkt auf main |
| 25.10.2026 | Jira über „GitHub for Atlassian“ angebunden, Projekt-Key `AIP6`, keine Smart Commits (Abschnitt 3.1, ADR 0006); Platzhalter `LAB` in `CONTRIBUTING.md` und PR-Vorlage ersetzt | Jira-/GitHub-Oberfläche, Branches `AIP6-9-JIRA-TEST` (Test) und `docs/AIP6-9-jira-doku` |
| 26.10.2026 | CI-Pipeline mit GitHub Actions: Build und Tests bei jedem Pull Request und jedem Push auf `main`, Java 21 (Temurin), Gradle-Cache „basic“, Wrapper-Prüfung (Abschnitt 5, ADR 0007) | Branch `chore/AIP6-7-ci-pipeline` |
| 28.10.2026 | Angleichung an Pflichtenheft v1.2: Projektversion 0.1.0 in `gradle.properties`; JavaFX und Serverfenster im Server, Start ohne Fenster mit `--headless`; Javadoc-Prüfung im Build, Javadoc englisch; `.gitignore` um `logs/` und `server.properties`; Regeln für Javadoc und Anforderungs-IDs in `CONTRIBUTING.md`; PR-Vorlage mit Definition of Done (Abschnitt 4) | Branch `chore/AIP6-18-align-pflichtenheft` |
| 11.11.2026 | Branch-Schutz für `main` als Ruleset `protect-main`: nur per Pull Request, eine fremde Freigabe, Pflicht-Prüfung `build`, offene Kommentare erledigt, nur Squash; Notausgang für Owner nur über Pull Requests; kein `CODEOWNERS` (Abschnitt 6, ADR 0008) | GitHub-Oberfläche, Branch `docs/AIP6-16-branch-schutz-main` |
| 18.11.2026 | Testabdeckung mit JaCoCo: Bericht nach jedem Testlauf; Mindestwerte für `core` und `server` laut Testplan 5.1 vorbereitet, scharf ab Phase 3; Pipeline mit `--continue`, Test- und Abdeckungsberichte als Artefakt `testberichte`, `actions/upload-artifact@v7` (Abschnitte 4.8, 5.3, 5.7) | Branch `chore/AIP6-15-testberichte-testabdeckung` |
| 27.11.2026 | Mindestwerte der Testabdeckung scharf geschaltet: `jacocoTestCoverageVerification` hängt an `check`, `build` scheitert bei Unterschreitung (Abschnitt 4.8) | Branch `chore/AIP6-67-mindestwerte-scharf-schalten` |
| 07.12.2026 | JaCoCo-Regel für die Prüfklassen im Server: 100 % Zweigabdeckung für V-01, V-16, V-17; Jackson als `api` in `protocol` und „JSON nur über den Codec“ festgehalten (Abschnitte 4.4, 4.8) | Branch `chore/AIP6-65-jacoco-server` |
| 10.12.2026 | Plattformtest unter Windows und macOS per Knopfdruck (Abschnitt 5.8, ADR 0009); Abgabe-Routine mit Tag-Schema, Projektversion und Checkliste (Abschnitt 7); Vorlage für Testprotokolle (`docs/testprotokolle/`) | Branch `chore/AIP6-17-abgabe-routine` |
| 13.12.2026 | JaCoCo-Regel für die übrigen Prüfklassen im Server: 100 % Zweigabdeckung auch für V-02 bis V-04, V-13, V-14; damit sind alle Prüfklassen im Server erfasst (Abschnitt 4.8) | Branch `chore/AIP6-69-jacoco-server-restliche-pruefklassen` |
| 13.12.2026 | Nachträge zur Server-GUI (AIP6-36): FXML-Controller von der Abdeckung ausgenommen; `javafx.fxml` in Server und Client; Einstellungsdialog, `server.properties` und Protokoll-Appender beschrieben (Abschnitte 4.8, 4.10) | Branch `docs/AIP6-36-server-gui` |
| 19.12.2026 | Status-Badge der Pipeline (`build.yml`, nur `main`) in der README | PR #29, Branch `docs/AIP6-75-status-badge` |
| 19.12.2026 | Statische Analyse: Checkstyle mit kleinem Regelwerk (`config/checkstyle/checkstyle.xml`, Haupt- und Testcode) und SpotBugs (nur hohe Priorität, nur Hauptcode), beide sofort scharf; Analyseberichte im Artefakt `testberichte` (Abschnitte 4.1, 4.5, 4.6, 4.9, 4.11, 5.3, 5.6, 5.7, ADR 0010); Regeln für das Team in `CONTRIBUTING.md` | Branch `chore/AIP6-59-statische-analyse` |

