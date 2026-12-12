package jellyfinprogress;

import java.nio.file.Path;
import java.util.concurrent.*;

import jellyfinprogress.client.HttpJellyfinClient;
import jellyfinprogress.config.AppConfig;
import jellyfinprogress.store.SqliteWatchedStore;
import jellyfinprogress.web.WatchedWebServer;

public final class Main {
	private Main() {
	}

	public static void main(String[] args) throws Exception {
		Path configPath = Path.of(args.length > 0 ? args[0] : "config/application.properties");
		AppConfig c = AppConfig.load(configPath);
		if (c.apiToken().isBlank())
			System.err.println("WARNUNG: JELLYFIN_API_TOKEN ist nicht konfiguriert. Endpunktzugriff kann scheitern.");
		var client = new HttpJellyfinClient(c.serverUrl(), c.apiToken());
		var watchedStore = new SqliteWatchedStore(java.nio.file.Path.of("data/watched.db"));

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
						java.time.Instant.now(), played.size(), watchedStore.all().size());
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
