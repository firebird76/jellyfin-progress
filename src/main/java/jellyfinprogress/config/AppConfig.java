package jellyfinprogress.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Configuration file values can be overridden by JELLYFIN_* environment
 * variables.
 */
public record AppConfig(String serverUrl, String apiToken, long pollSeconds, Path dataFile,
		boolean externalSyncEnabled, int webPort) {
	public static AppConfig load(Path file) throws IOException {
		Properties p = new Properties();
		if (Files.exists(file))
			try (InputStream in = Files.newInputStream(file)) {
				p.load(in);
			}
		String url = value("JELLYFIN_SERVER_URL", p, "jellyfin.serverUrl", "http://localhost:8096").replaceAll("/+$",
				"");
		java.net.URI parsed = java.net.URI.create(url);
		if (!("http".equalsIgnoreCase(parsed.getScheme()) || "https".equalsIgnoreCase(parsed.getScheme()))
				|| parsed.getHost() == null)
			throw new IllegalArgumentException("jellyfin.serverUrl muss eine absolute HTTP(S)-URL sein");
		String token = value("JELLYFIN_API_TOKEN", p, "jellyfin.apiToken", "").trim();
		long poll;
		try {
			poll = Long.parseLong(value("JELLYFIN_POLL_SECONDS", p, "poll.seconds", "30").trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("poll.seconds muss eine ganze Zahl sein", e);
		}
		if (poll < 5)
			throw new IllegalArgumentException("poll.seconds muss mindestens 5 betragen");
		Path data = Path.of(value("PROGRESS_DATA_FILE", p, "storage.file", "data/progress.json"));
		boolean sync = Boolean.parseBoolean(value("EXTERNAL_SYNC_ENABLED", p, "external.enabled", "false"));
		int webPort;
		try {
			webPort = Integer.parseInt(value("WEB_PORT", p, "web.port", "8080").trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("web.port muss eine ganze Zahl sein", e);
		}
		if (webPort < 1 || webPort > 65535)
			throw new IllegalArgumentException("web.port muss zwischen 1 und 65535 liegen");
		return new AppConfig(url, token, poll, data, sync, webPort);
	}

	private static String value(String env, Properties p, String key, String fallback) {
		String v = System.getenv(env);
		return v != null && !v.isBlank() ? v : p.getProperty(key, fallback);
	}
}
