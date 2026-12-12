package jellyfinprogress.web;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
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
 *
 * Aufruf: http://localhost:&lt;port&gt;/watched
 * Filter: ?type=Movie|Episode&amp;user=&lt;name&gt;&amp;q=&lt;text&gt;
 */
public final class WatchedWebServer {

	private final HttpServer server;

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

	public void start() {
		server.start();
	}

	public void stop() {
		server.stop(0);
	}

	public int port() {
		return server.getAddress().getPort();
	}

	private static Map<String, String> queryParams(String rawQuery) {
		if (rawQuery == null || rawQuery.isBlank())
			return Map.of();
		return java.util.Arrays.stream(rawQuery.split("&")).map(s -> s.split("=", 2))
				.filter(p -> p.length == 2 && !p[0].isBlank())
				.collect(Collectors.toMap(p -> p[0], p -> java.net.URLDecoder.decode(p[1], StandardCharsets.UTF_8)));
	}

	private static String num(Integer n) {
		return n == null ? "–" : n.toString();
	}

	private static String renderPage(List<WatchedRecord> all, Map<String, String> params) {
		String type = params.getOrDefault("type", "");
		String user = params.getOrDefault("user", "");
		String q = params.getOrDefault("q", "").toLowerCase();

		var filtered = all.stream()
				.filter(r -> type.isBlank() || r.itemType().equalsIgnoreCase(type))
				.filter(r -> user.isBlank() || r.userName().toLowerCase().contains(user.toLowerCase()))
				.filter(r -> q.isBlank() || r.itemName().toLowerCase().contains(q)
						|| (r.seriesName() != null && r.seriesName().toLowerCase().contains(q)))
				.sorted(Comparator.comparing(WatchedRecord::firstSeenAt).reversed())
				.toList();

		StringBuilder rows = new StringBuilder();
		for (var r : filtered) {
			rows.append("<tr><td>").append(esc(r.userName())).append("</td><td>").append(esc(r.itemType()))
					.append("</td><td>").append(esc(r.itemName())).append("</td><td>")
					.append(r.seriesName() == null ? "–" : esc(r.seriesName())).append("</td><td>")
					.append(num(r.seasonNumber())).append("</td><td>")
					.append(num(r.episodeNumber())).append("</td><td>")
					.append(r.firstSeenAt()).append("</td></tr>");
		}
		if (filtered.isEmpty())
			rows.append("<tr><td colspan='7'><em>Keine Einträge gefunden.</em></td></tr>");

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
				<table><thead><tr><th>Benutzer</th><th>Typ</th><th>Titel</th><th>Serie</th><th>Staffel</th><th>Folge</th><th>Zuerst gesehen</th></tr></thead>
				<tbody>%s</tbody></table>
				</body></html>
				""".formatted(all.size(),
					"Movie".equalsIgnoreCase(type) ? " selected" : "",
					"Episode".equalsIgnoreCase(type) ? " selected" : "",
					esc(user), esc(params.getOrDefault("q", "")), rows);
	}

	private static String esc(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
