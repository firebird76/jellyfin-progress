package jellyfinprogress.web;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.sun.net.httpserver.HttpServer;

import jellyfinprogress.model.WatchedRecord;
import jellyfinprogress.store.WatchedStore;

/**
 * Sehr schlichte Weboberfläche, um die dauerhaft gespeicherten „gesehen"-Einträge
 * anzusehen. Läuft ohne zusätzliches Framework auf dem JDK-eigenen HttpServer.
 * <p>
 * Aufruf: {@code http://localhost:<port>/watched}<br>
 * Filter: {@code ?type=Movie|Episode&user=<name>&q=<text>}
 * <p>
 * <b>Hinweis:</b> Die Oberfläche hat keine Authentifizierung und lauscht auf allen
 * Netzwerkschnittstellen. Sie sollte nur in vertrauenswürdigen Netzen oder hinter
 * einem Reverse-Proxy mit Zugriffsschutz erreichbar sein.
 */
public final class WatchedWebServer {

	private final HttpServer server;

	/**
	 * Erzeugt den Webserver (startet ihn aber noch nicht).
	 *
	 * @param port  TCP-Port; 0 wählt einen freien Port
	 * @param store Speicher, aus dem die Einträge gelesen werden
	 * @throws IOException wenn der Port nicht geöffnet werden kann
	 */
	public WatchedWebServer(int port, WatchedStore store) throws IOException {
		server = HttpServer.create(new InetSocketAddress(port), 0);
		server.createContext("/", exchange -> {
			if (!"/watched".equals(exchange.getRequestURI().getPath())) {
				exchange.getResponseHeaders().add("Location", "/watched");
				exchange.sendResponseHeaders(302, -1);
				exchange.close();
				return;
			}
			Map<String, String> params = queryParams(exchange.getRequestURI().getRawQuery());
			String html = renderPage(store.all(), params);
			byte[] body = html.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
			exchange.sendResponseHeaders(200, body.length);
			try (OutputStream os = exchange.getResponseBody()) {
				os.write(body);
			}
		});
	}

	/** Startet den Webserver. */
	public void start() {
		server.start();
	}

	/** Stoppt den Webserver sofort. */
	public void stop() {
		server.stop(0);
	}

	/**
	 * Liefert den tatsächlich verwendeten Port (relevant, wenn Port 0 angefordert wurde).
	 *
	 * @return der lokale TCP-Port
	 */
	public int port() {
		return server.getAddress().getPort();
	}

	/**
	 * Zerlegt einen rohen Query-String in Schlüssel/Wert-Paare. Kommt ein
	 * Parameter mehrfach vor, gilt der erste Wert.
	 */
	private static Map<String, String> queryParams(String rawQuery) {
		if (rawQuery == null || rawQuery.isBlank())
			return Map.of();
		return Arrays.stream(rawQuery.split("&")).map(s -> s.split("=", 2))
				.filter(p -> p.length == 2 && !p[0].isBlank())
				.collect(Collectors.toMap(p -> p[0], p -> URLDecoder.decode(p[1], StandardCharsets.UTF_8),
						(first, second) -> first));
	}

	/** Formatiert eine optionale Zahl; {@code null} wird als Gedankenstrich angezeigt. */
	private static String num(Integer n) {
		return n == null ? "–" : n.toString();
	}

	/** Formatiert einen optionalen Zeitpunkt; {@code null} wird als Gedankenstrich angezeigt. */
	private static String fmt(Instant t) {
		return t == null ? "–" : t.toString();
	}

	/** Prüft null-sicher, ob {@code text} den (bereits kleingeschriebenen) Suchbegriff enthält. */
	private static boolean containsIgnoreCase(String text, String lowerNeedle) {
		return text != null && text.toLowerCase().contains(lowerNeedle);
	}

	/** Baut die komplette HTML-Seite inklusive Filterformular und Tabelle. */
	private static String renderPage(List<WatchedRecord> all, Map<String, String> params) {
		String type = params.getOrDefault("type", "");
		String user = params.getOrDefault("user", "");
		String q = params.getOrDefault("q", "").toLowerCase();
		String userLower = user.toLowerCase();

		var filtered = all.stream()
				.filter(r -> type.isBlank() || type.equalsIgnoreCase(r.itemType()))
				.filter(r -> user.isBlank() || containsIgnoreCase(r.userName(), userLower))
				.filter(r -> q.isBlank() || containsIgnoreCase(r.itemName(), q)
						|| containsIgnoreCase(r.seriesName(), q))
				.sorted(Comparator.comparing(WatchedRecord::firstSeenAt).reversed())
				.toList();

		StringBuilder rows = new StringBuilder();
		for (var r : filtered) {
			rows.append("<tr><td>").append(esc(r.userName())).append("</td><td>").append(esc(r.itemType()))
					.append("</td><td>").append(esc(r.itemName())).append("</td><td>")
					.append(r.seriesName() == null ? "–" : esc(r.seriesName())).append("</td><td>")
					.append(num(r.seasonNumber())).append("</td><td>")
					.append(num(r.episodeNumber())).append("</td><td>")
					.append(r.firstSeenAt()).append("</td><td>")
					.append(fmt(r.addedToJellyfinAt())).append("</td></tr>");
		}
		if (filtered.isEmpty())
			rows.append("<tr><td colspan='8'><em>Keine Einträge gefunden.</em></td></tr>");

		return """
				<!DOCTYPE html>
				<html lang="de"><head><meta charset="utf-8">
				<title>Gesehene Inhalte – Jellyfin Progress</title>
				<style>
					body{font-family:system-ui,sans-serif;margin:2rem;color:#222}
					table{border-collapse:collapse;width:100%%}
					th,td{border:1px solid #ccc;padding:.4rem .6rem;text-align:left}
					th{background:#f0f0f0}
					form{margin-bottom:1rem}
					input,select{padding:.3rem .4rem}
				</style></head><body>
				<h1>Gesehene Inhalte (%d)</h1>
				<form method="get" action="/watched">
					<select name="type">
						<option value="">Alle Typen</option>
						<option value="Movie"%s>Filme</option>
						<option value="Episode"%s>Episoden</option>
					</select>
					<input name="user" placeholder="Benutzer" value="%s">
					<input name="q" placeholder="Titel / Serie suchen" value="%s">
					<button type="submit">Filtern</button>
				</form>
				<table><thead><tr><th>Benutzer</th><th>Typ</th><th>Titel</th><th>Serie</th><th>Staffel</th><th>Folge</th><th>Zuerst gesehen</th><th>Zu Jellyfin hinzugefügt</th></tr></thead>
				<tbody>%s</tbody></table>
				</body></html>
				""".formatted(all.size(),
					"Movie".equalsIgnoreCase(type) ? " selected" : "",
					"Episode".equalsIgnoreCase(type) ? " selected" : "",
					esc(user), esc(params.getOrDefault("q", "")), rows);
	}

	/** Maskiert HTML-Sonderzeichen; {@code null} wird zu einem leeren String. */
	private static String esc(String s) {
		if (s == null)
			return "";
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
