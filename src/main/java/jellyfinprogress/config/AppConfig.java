package jellyfinprogress.config;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Konfiguration der Anwendung.
 * <p>
 * Werte aus der Properties-Datei können durch Umgebungsvariablen überschrieben
 * werden (z. B. {@code JELLYFIN_API_TOKEN}). Fehlt eine Einstellung, wird ein
 * sinnvoller Standardwert verwendet.
 *
 * @param serverUrl           Basis-URL des Jellyfin-Servers ohne abschließenden Slash
 * @param apiToken            Jellyfin-API-Token (kann leer sein)
 * @param externalSyncEnabled Platzhalter-Schalter für eine (noch nicht vorhandene) externe Synchronisierung
 * @param webPort             Port der Weboberfläche (1 bis 65535)
 */
public record AppConfig(String serverUrl, String apiToken, boolean externalSyncEnabled, int webPort) {

	/**
	 * Lädt die Konfiguration aus einer Properties-Datei und den Umgebungsvariablen.
	 * Existiert die Datei nicht, werden nur Umgebungsvariablen und Standardwerte
	 * verwendet.
	 *
	 * @param file Pfad zur Properties-Datei
	 * @return die validierte Konfiguration
	 * @throws IOException              wenn die Datei existiert, aber nicht gelesen werden kann
	 * @throws IllegalArgumentException wenn die Server-URL oder der Web-Port ungültig ist
	 */
	public static AppConfig load(Path file) throws IOException {
		Properties p = new Properties();
		if (Files.exists(file))
			try (InputStream in = Files.newInputStream(file)) {
				p.load(in);
			}
		String url = value("JELLYFIN_SERVER_URL", p, "jellyfin.serverUrl", "http://localhost:8096").replaceAll("/+$",
				"");
		URI parsed = URI.create(url);
		if (!("http".equalsIgnoreCase(parsed.getScheme()) || "https".equalsIgnoreCase(parsed.getScheme()))
				|| parsed.getHost() == null)
			throw new IllegalArgumentException("jellyfin.serverUrl muss eine absolute HTTP(S)-URL sein");
		String token = value("JELLYFIN_API_TOKEN", p, "jellyfin.apiToken", "").trim();
		boolean sync = Boolean.parseBoolean(value("EXTERNAL_SYNC_ENABLED", p, "external.enabled", "false"));
		int webPort;
		try {
			webPort = Integer.parseInt(value("WEB_PORT", p, "web.port", "8080").trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("web.port muss eine ganze Zahl sein", e);
		}
		if (webPort < 1 || webPort > 65535)
			throw new IllegalArgumentException("web.port muss zwischen 1 und 65535 liegen");
		return new AppConfig(url, token, sync, webPort);
	}

	/**
	 * Liefert den Wert einer Einstellung: zuerst Umgebungsvariable, dann
	 * Properties-Datei, dann Standardwert.
	 */
	private static String value(String env, Properties p, String key, String fallback) {
		String v = System.getenv(env);
		return v != null && !v.isBlank() ? v : p.getProperty(key, fallback);
	}
}
