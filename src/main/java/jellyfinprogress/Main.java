package jellyfinprogress;

import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import jellyfinprogress.client.HttpJellyfinClient;
import jellyfinprogress.config.AppConfig;
import jellyfinprogress.store.SqliteWatchedStore;
import jellyfinprogress.web.WatchedWebServer;

/**
 * Einstiegspunkt der Anwendung.
 * <p>
 * Startet die Weboberfläche und gleicht einmal täglich alle in Jellyfin als
 * gesehen markierten Filme und Episoden mit der lokalen SQLite-Datenbank
 * {@code data/watched.db} ab.
 */
public final class Main {

	/** Pfad der SQLite-Datenbank (im Docker-Image liegt hier das Volume). */
	private static final Path DATABASE_FILE = Path.of("data/watched.db");

	private Main() {
	}

	/**
	 * Startet die Anwendung.
	 *
	 * @param args optional: Pfad zur Properties-Datei (Standard:
	 *             {@code config/application.properties})
	 * @throws Exception wenn Konfiguration, Datenbank oder Webserver nicht gestartet werden können
	 */
	public static void main(String[] args) throws Exception {
		Path configPath = Path.of(args.length > 0 ? args[0] : "config/application.properties");
		AppConfig c = AppConfig.load(configPath);
		if (c.apiToken().isBlank())
			System.err.println("WARNUNG: JELLYFIN_API_TOKEN ist nicht konfiguriert. Endpunktzugriff kann scheitern.");
		var client = new HttpJellyfinClient(c.serverUrl(), c.apiToken());
		var watchedStore = new SqliteWatchedStore(DATABASE_FILE);

		var web = new WatchedWebServer(c.webPort(), watchedStore);
		web.start();
		System.out.printf("Weboberfläche für gesehene Inhalte: http://localhost:%d/watched%n", web.port());

		if (c.externalSyncEnabled())
			System.out.println(
					"Externe Synchronisierung ist eingeschaltet konfiguriert, aber noch nicht implementiert (Extension Point: ExternalProgressSync). Keine externe Übertragung.");
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "jellyfin-poller");
			t.setDaemon(false);
			return t;
		});

		// Vollabgleich aller gesehenen Filme/Episoden – einmal täglich
		Runnable watchedSync = () -> {
			try {
				var played = client.playedItems();
				for (var w : played)
					watchedStore.markWatched(w);
				System.out.printf("%s: Vollabgleich gesehen: %d Inhalte abgeglichen; %d dauerhaft gespeichert%n",
						Instant.now(), played.size(), watchedStore.all().size());
			} catch (Exception e) {
				System.err.println("Watched-Vollabgleich fehlgeschlagen: " + e.getMessage());
			}
		};
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			web.stop();
			scheduler.shutdown();
		}, "shutdown"));
		scheduler.scheduleWithFixedDelay(watchedSync, 0, 24, TimeUnit.HOURS);
	}
}
