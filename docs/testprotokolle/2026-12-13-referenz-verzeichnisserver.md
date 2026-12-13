# Testprotokoll: Prüfung gegen den lokalen Referenz-Verzeichnisserver

| | |
|---|---|
| Test | Anbindung an den lokalen Referenz-Verzeichnisserver |
| Anforderungen | F-101, F-102, F-103, F-104, F-105 |
| Anlass | Abschluss AIP6-37 |
| Datum | 13.12.2026|
| Version | 0.1.0 |
| Commit | `354e723`|
| Protokoll | Franziska |
| Verzeichnisserver | Lokaler Referenz-Verzeichnisserver aus lab-protocol, Commit 2202f94, http://localhost:8080, eigener Key |
| Betriebssystem | macOS Golden Gate, 27.2.1, 26B131|

## Vorbereitung

1. In `server/server.properties` (liegt nicht im Repository) eintragen:
   `directory.url=http://localhost:8080` und
   `directory.apiKey= eigener Key`.
2. Prüfen, dass der Key nicht im Git-Status auftaucht: `git status` zeigt
   `server.properties` nicht an.
3. Serverliste von Hand ansehen: `curl localhost:8080/api/servers`.

## Prüfschritte

Ergebnis: ✅ wie erwartet · ❌ abweichend (Bemerkung und Bug-Ticket) ·
– nicht geprüft (Grund in der Bemerkung).

| Nr. | Anforderung | Schritt | Erwartet | Ergebnis | Bemerkung |
|---|---|---|---|---|---|
| 1 | F-101 | Server starten: `./gradlew :server:run --args="--headless"` | Konsole zeigt `Registered in the directory as "…" at <host>:9000 (id srv-…)` | ✅| |
| 2 | F-101 | `curl localhost:8080/api/servers` | Unser Server steht in der Liste mit Name, Host und Port 9000 | ✅| |
| 3 | F-102 | 30 s warten, Liste erneut abrufen | Unser Server steht weiterhin in der Liste (Heartbeat alle 10 s), Status `LOBBY` | ✅| |
| 4 | F-104 | Client starten: `./gradlew :client-desktop:run --args="--directory=http://localhost:8080"` (mit `http://`, ohne meldet der Client „invalid URI scheme“) | Verbindungsbildschirm zeigt unseren Server (und ggf. Server anderer Gruppen) | ✅| |
| 5 | F-104 | Im Client „Aktualisieren“ drücken | Liste wird neu geladen | ✅| |
| 6 | F-103 | Server in der Konsole mit Strg+C beenden | Konsole zeigt `Unregistered from the directory` | ✅| |
| 7 | F-103 | `curl localhost:8080/api/servers` | Unser Server steht nicht mehr in der Liste | ✅| |
| 8 | F-105 | `directory.url` auf eine nicht erreichbare Adresse setzen (z. B. `http://localhost:1`), Server starten | Server startet trotzdem; Protokoll zeigt eine Warnung `Directory not available …` | ✅| |
| 9 | F-102 | Verzeichnis neu starten, während unser Server läuft; danach `curl localhost:8080/api/servers` | Nach höchstens 10 s bekommt der Heartbeat `404`; Protokoll zeigt `Directory no longer knows server …, registering again`, danach `Registered in the directory …`; unser Server steht wieder in der Liste | ✅| |
| 10 | F-105 | Verzeichnis stoppen, während unser Server läuft | Unser Server läuft weiter (Clients können sich weiter verbinden); Protokoll zeigt einmal `Directory not available, the server keeps running without it: …` | ✅| |
| 11 | F-101, F-105 | Falschen Team-Key in `directory.apiKey` eintragen, Server starten | Protokoll zeigt `Directory not available, the server keeps running without it: Registration failed with HTTP 401: {"error":"INVALID_API_KEY"}`; der Server läuft weiter | ✅ | Lokal gegen den Referenz-Verzeichnisserver geprüft (13.12.2026) |
| 12 | F-104, F-105 | Client mit nicht erreichbarem Verzeichnis starten: `--directory=http://localhost:1` | Kein Absturz; Serverliste ist leer, der Verbindungsbildschirm zeigt „Keine Server gefunden. Direkt verbinden ist weiterhin möglich.“; Direktverbindung über Host und Port funktioniert | ✅| |

## Ergebnis

bestanden ✅
Gefundene Fehler: keine

Der Test wurde nur mit dem Referenz Verzeichnisserver aus lab-protocol, (Commit: 2202f94) lokal getestet. 
Prüfung mit dem gemeinsamen Verzeichnisserver folgt, sobald dieser auf finalem Stand ist. Prüfung bekommt dann eigenes Protokoll.
