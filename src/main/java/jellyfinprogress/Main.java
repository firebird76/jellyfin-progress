package jellyfinprogress;

import java.nio.file.Path;
import java.util.concurrent.*;

import jellyfinprogress.client.HttpJellyfinClient;
import jellyfinprogress.config.AppConfig;
import jellyfinprogress.store.JsonFileProgressStore;
import jellyfinprogress.store.SqliteProgressStore;

public final class Main {
	private Main() {
	}

	public static void main(String[] args) throws Exception {
		Path configPath = Path.of(args.length > 0 ? args[0] : "config/application.properties");
		AppConfig c = AppConfig.load(configPath);
		if (c.apiToken().isBlank())
			System.err.println("WARNUNG: JELLYFIN_API_TOKEN ist nicht konfiguriert. Endpunktzugriff kann scheitern.");
		var client = new HttpJellyfinClient(c.serverUrl(), c.apiToken());
	//	var store = new JsonFileProgressStore(c.dataFile());
		var store=new SqliteProgressStore(java.nio.file.Path.of("data/progress.db"));

		if (c.externalSyncEnabled())
			System.out.println(
					"Externe Synchronisierung ist eingeschaltet konfiguriert, aber noch nicht implementiert (Extension Point: ExternalProgressSync). Keine externe Übertragung.");
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "jellyfin-poller");
			t.setDaemon(false);
			return t;
		});
		Runnable poll = () -> {
			try {
				var sessions = client.activeProgress();
				for (var progress : sessions)
					store.upsert(progress);
				System.out.printf("%s: %d aktive Wiedergaben erfasst; %d gespeicherte Datensätze%n",
						java.time.Instant.now(), sessions.size(), store.all().size());
			} catch (Exception e) {
				System.err.println("Polling/Speicherung fehlgeschlagen: " + e.getMessage());
			}
		};
		Runtime.getRuntime().addShutdownHook(new Thread(scheduler::shutdown, "shutdown"));
		scheduler.scheduleWithFixedDelay(poll, 0, c.pollSeconds(), TimeUnit.SECONDS);
	}
}
