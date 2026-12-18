# Jellyfin Progress – Gesehen-Tracker

Kleines Java-25/Maven-Projekt, das alle in Jellyfin als **gesehen** markierten Filme und Episoden einmal täglich abruft und **dauerhaft** in einer lokalen SQLite-Datenbank speichert. Die Einträge lassen sich über eine schlichte Weboberfläche ansehen und filtern. Es ist kein Jellyfin-Plugin und keine Synchronisierung zu einem Drittanbieter.

## Funktionen

- Holt per Jellyfin-API alle gesehenen Filme und Episoden aller Benutzer (Vollabgleich beim Start und danach alle 24 Stunden).
- Speichert jeden Eintrag genau einmal pro Benutzer und Inhalt in `data/watched.db` (SQLite). Bestehende Einträge werden nie verändert oder gelöscht, auch wenn der Inhalt in Jellyfin später wieder als ungesehen markiert wird.
- Weboberfläche unter `http://localhost:8080/watched` mit Filter nach Typ, Benutzer und Titel/Serie.
- Konfiguration über Properties-Datei, Umgebungsvariablen haben Vorrang.
- `WatchedStore`, `JellyfinClient` und `ExternalProgressSync` sind austauschbare Erweiterungspunkte.

## Voraussetzungen

- JDK 25 und Maven 3.8+ (nur zum selbst Bauen)
- oder Docker
- Netzwerkzugriff zum Jellyfin-Server

## Konfiguration

| Property | Umgebungsvariable | Standard | Bedeutung |
|---|---|---|---|
| `jellyfin.serverUrl` | `JELLYFIN_SERVER_URL` | `http://localhost:8096` | Basis-URL ohne abschließenden Slash |
| `jellyfin.apiToken` | `JELLYFIN_API_TOKEN` | leer | Jellyfin-API-Token; bevorzugt nur per Umgebungsvariable setzen |
| `web.port` | `WEB_PORT` | `8080` | Port der Weboberfläche (1–65535) |
| `external.enabled` | `EXTERNAL_SYNC_ENABLED` | `false` | Platzhalter, schaltet noch keine Übertragung ein |

Der Token wird als `X-Emby-Token`-Header gesendet. Verwende einen Token mit minimalen Rechten und lege keine Zugangsdaten in die Versionsverwaltung. Konfigurations- und Laufzeitdaten sind per `.gitignore` ausgeschlossen.

Die Datenbank liegt fest unter `data/watched.db` relativ zum Arbeitsverzeichnis.

## Start aus dem Quellcode

```sh
cp config/application.properties.example config/application.properties
# config/application.properties anpassen
export JELLYFIN_API_TOKEN='hier-lokal-einsetzen'
mvn verify
java -jar target/jellyfin-progress-tracker-0.1.0.jar
```

Das JAR benötigt den Ordner `target/lib/` neben sich (dort liegen die Abhängigkeiten, das Manifest verweist darauf). Ein anderer Pfad zur Properties-Datei kann als erstes Argument übergeben werden.

## Start mit Docker

```sh
docker build -t jellyfin-progress .
docker run -d --name jellyfin-progress \
  -e JELLYFIN_SERVER_URL=http://jellyfin:8096 \
  -e JELLYFIN_API_TOKEN=hier-einsetzen \
  -p 8080:8080 \
  -v jellyfin-progress-data:/app/data \
  jellyfin-progress
```

Das Volume `/app/data` enthält die Datenbank `watched.db`. Der Container läuft nicht als root.

Veröffentlichte Images gibt es in der GitHub Container Registry: `ghcr.io/firebird76/jellyfin-progress`.

## Releases

Ein Git-Tag der Form `vX.Y.Z` löst zwei Workflows aus:

- **Release:** Baut und testet das Projekt und veröffentlicht ein GitHub-Release mit einem ZIP (`jellyfin-progress-<version>.zip`, enthält JAR und `lib/`). Der Tag muss zur Version in der `pom.xml` passen.
- **Docker:** Veröffentlicht das Image mit den Tags `X.Y.Z`, `X.Y` und – nur für stabile Versionen – `latest`.

Die CI (`ci.yml`) baut und testet bei jedem Push und Pull Request auf `main`.

## Sicherheit

Die Weboberfläche hat **keine Authentifizierung** und lauscht auf allen Netzwerkschnittstellen. Sie zeigt, welcher Benutzer was gesehen hat. Betreibe sie nur in vertrauenswürdigen Netzen oder hinter einem Reverse-Proxy mit Zugriffsschutz.

## Grenzen

- Es wird nur der Zustand „gesehen" gespeichert, kein Wiedergabefortschritt und kein Verlauf.
- Der Abgleich läuft einmal täglich; neu gesehene Inhalte erscheinen also mit bis zu 24 Stunden Verzögerung.
- Es gibt keine Rückschreibung nach Jellyfin und keine externe Synchronisierung. `ExternalProgressSync` ist nur ein Interface, `external.enabled` löst keine Übertragung aus.
- Kein Backoff bei Fehlern, keine Metriken, nur einfache Konsolenausgaben. Schlägt ein Abgleich fehl, wird beim nächsten Intervall erneut versucht.
- Die Implementierung ist für einen einzelnen Prozess gedacht, nicht für parallele Instanzen auf derselben Datenbank.

## Tests

`mvn test` führt Tests für das Modell `WatchedRecord` und den SQLite-Speicher aus. Es werden weder ein Jellyfin-Server noch externe APIs benötigt.
