# Jellyfin Playback Progress Tracker

Kleines Java-17/Maven-Projekt, das Jellyfin-Sitzungen periodisch abfragt und den beobachteten Wiedergabefortschritt lokal in einer JSON-Datei ablegt. Es ist ein Ausgangspunkt für eigene Fortschritts-Reconciliation, kein Jellyfin-Plugin und keine fertige Synchronisierung zu einem Drittanbieter.

## Funktionen

- Liest aktive Sitzungen über `GET /Sessions`.
- Erfasst pro `UserId` und Medien-`Id` den letzten beobachteten `PositionTicks`-Wert, Pause-Status und Beobachtungszeit.
- Legt Datensätze per Schlüsselpaar Benutzer/Medium in einer lokalen Datei ab. Erneute Beobachtungen aktualisieren den vorhandenen Datensatz.
- Konfiguration über Properties-Datei mit Umgebungsvariablen als sichere Überschreibung.
- `ProgressStore`, `JellyfinClient` und `ExternalProgressSync` sind austauschbare Erweiterungspunkte.

## Voraussetzungen

- JDK 17 oder neuer
- Maven 3.8+
- Netzwerkzugriff vom Laufzeitprozess zum Jellyfin-Server. Maven lädt beim ersten Build erforderliche Abhängigkeiten aus den konfigurierten Maven-Repositories.

## Konfiguration und Start

```sh
cp config/application.properties.example config/application.properties
# config/application.properties anpassen
export JELLYFIN_API_TOKEN='hier-lokal-einsetzen'
mvn test
mvn package
java -jar target/jellyfin-progress-tracker-0.1.0.jar
```

Ohne Argument wird `config/application.properties` gelesen. Ein anderer Properties-Pfad kann als erstes Argument angegeben werden:

```sh
java -jar target/jellyfin-progress-tracker-0.1.0.jar /pfad/zu/application.properties
```

### Einstellungen

| Property | Umgebungsvariable | Standard | Bedeutung |
|---|---|---|---|
| `jellyfin.serverUrl` | `JELLYFIN_SERVER_URL` | `http://localhost:8096` | Basis-URL ohne abschließenden Slash |
| `jellyfin.apiToken` | `JELLYFIN_API_TOKEN` | leer | Jellyfin-API-Token; bevorzugt nur per Environment setzen |
| `poll.seconds` | `JELLYFIN_POLL_SECONDS` | `30` | Polling-Intervall, Minimum 5 Sekunden |
| `storage.file` | `PROGRESS_DATA_FILE` | `data/progress.json` | Lokaler JSON-Dateipfad |
| `external.enabled` | `EXTERNAL_SYNC_ENABLED` | `false` | Platzhalterflag; schaltet noch keine Übertragung ein |

Der Token wird als `X-Emby-Token`-Header übermittelt. Verwenden Sie nur einen Token mit den minimal erforderlichen Rechten. Keine Zugangsdaten gehören in Versionsverwaltung; Konfigurations- und Laufzeitdaten sind durch `.gitignore` ausgeschlossen.

## Fortschrittsdaten und Reconciliation

Die Datei speichert einen letzten Snapshot, keinen Verlauf. `PositionTicks` ist in Jellyfin-Ticks (10.000.000 pro Sekunde) und wird unverändert abgelegt. Pro Poll wird der letzte beobachtete Wert für dieselbe Benutzer-/Medienkombination ersetzt. Dadurch werden auch Zurückspulen und Positionskorrekturen abgebildet. Es wird keine Regel angewendet, welcher Wert aus mehreren Geräten „gewinnen“ soll; bei parallelen aktiven Sitzungen kann die Iterationsreihenfolge des Server-Endpunkts entscheidend sein.

Die JSON-Datei wird über eine temporäre Datei und Umbenennung geschrieben. Die Implementierung ist für einen einzelnen Prozess gedacht, nicht für parallele Instanzen. Für umfangreichere Nutzung empfiehlt sich eine SQLite-Implementierung von `ProgressStore`, ergänzt um Transaktionen und ein Änderungsprotokoll.

## Grenzen und bekannte Lücken

- **Polling sieht nur aktive Sitzungen, die `/Sessions` gerade liefert.** Zwischen zwei Abrufen beendete oder sehr kurze Wiedergaben sowie deren finale Position können fehlen. Abstürze und Netzwerkausfälle können letzte Fortschrittsänderungen verlieren.
- **Kein Webhook/Event-Listener:** Es werden keine Jellyfin-Webhooks registriert oder verarbeitet. Polling ist kein Ersatz für vollständige Wiedergabeereignisse.
- **Keine belastbare Geräte-/Session-Konfliktauflösung:** Es werden weder Geräte-Session-IDs gespeichert noch konkurrierende Playback-Positionen zusammengeführt.
- **Keine Rückschreibung nach Jellyfin:** Das Programm beobachtet und speichert; es schreibt keine Fortschrittswerte über Jellyfins Playback-Endpunkte zurück.
- **Externe Synchronisierung fehlt:** `ExternalProgressSync` ist nur ein Interface. `external.enabled=true` dient als Konfigurationshinweis und löst keine externe API-Verbindung aus. Anbieter, Authentisierung, Mapping, Konfliktregel und Retry-Verhalten müssen vor Implementierung festgelegt werden. Es gibt keine externen API-Aufrufe in diesem Projekt.
- Der HTTP-Client meldet nicht erfolgreiche HTTP-Statuscodes und das Polling versucht es beim folgenden Intervall erneut; es gibt noch kein exponentielles Backoff, Metriken oder strukturiertes Logging.

## Tests

`mvn test` führt Tests für lokales Persistieren, Update und Benutzertrennung aus. Die Tests verwenden keinen Jellyfin-Server und keine externen APIs.
