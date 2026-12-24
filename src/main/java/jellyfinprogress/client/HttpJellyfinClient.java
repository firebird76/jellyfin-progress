package jellyfinprogress.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jellyfinprogress.model.WatchedRecord;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Liest über die Jellyfin-REST-API die als gesehen markierten Filme und Episoden
 * aller Benutzer. Pro Benutzer werden alle Seiten von {@code /Items?userId={id}}
 * abgefragt, bis {@code TotalRecordCount} erreicht ist. Der frühere Pfad
 * {@code /Users/{id}/Items} ist in Jellyfin veraltet und wird nicht mehr verwendet.
 */
public final class HttpJellyfinClient implements JellyfinClient {

	/** Anzahl der Einträge pro Anfrage an Jellyfin. */
	private static final int PAGE_SIZE = 500;

	private final String baseUrl, token;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final ObjectMapper mapper = new ObjectMapper();

	/**
	 * @param serverUrl Basis-URL des Jellyfin-Servers
	 * @param token     API-Token für den Authorization-Header
	 */
	public HttpJellyfinClient(String serverUrl, String token) {
		this.baseUrl = serverUrl;
		this.token = token;
	}

	/**
	 * Baut eine authentifizierte GET-Anfrage.
	 *
	 * @param url vollständige URL
	 * @return Request-Builder mit Accept- und ggf. Authorization-Header
	 */
	private HttpRequest.Builder authorizedGet(String url) {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET()
				.header("Accept", "application/json");
		if (!token.isBlank())
			b.header("Authorization", "MediaBrowser Token=\"" + token + "\"");
		return b;
	}

	/**
	 * Führt eine GET-Anfrage aus und parst die JSON-Antwort.
	 *
	 * @param url vollständige URL
	 * @return geparster JSON-Baum
	 * @throws IOException bei HTTP-Fehlern (Status außerhalb 2xx) oder ungültigem JSON
	 */
	private JsonNode getJson(String url) throws IOException, InterruptedException {
		HttpResponse<String> response = http.send(authorizedGet(url).build(), HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() < 200 || response.statusCode() >= 300)
			throw new IOException("Jellyfin " + url + " antwortete mit HTTP " + response.statusCode());
		return mapper.readTree(response.body());
	}

	/**
	 * Liefert alle als gesehen markierten Einträge aller Benutzer, seitenweise abgefragt.
	 * Verwendet den aktuellen Endpunkt {@code GET /Items} mit dem Parameter {@code userId}.
	 *
	 * @return unveränderliche Liste der Einträge
	 * @throws IOException          bei Netzwerk- oder HTTP-Fehlern
	 * @throws InterruptedException wenn der Aufruf unterbrochen wird
	 */
	@Override
	public List<WatchedRecord> playedItems() throws IOException, InterruptedException {
		List<WatchedRecord> results = new ArrayList<>();
		Instant now = Instant.now();
		JsonNode users = getJson(baseUrl + "/Users");
		if (users == null || !users.isArray())
			return results;
		for (JsonNode user : users) {
			String userId = user.path("Id").asText(null);
			String userName = user.path("Name").asText(null);
			if (userId == null || userId.isBlank())
				continue;
			int startIndex = 0;
			while (true) {
				// Neuer Endpunkt: die userId wird als Query-Parameter übergeben (URL-kodiert)
				JsonNode page = getJson(baseUrl + "/Items?userId="
						+ URLEncoder.encode(userId, StandardCharsets.UTF_8)
						+ "&IsPlayed=true&Recursive=true&Fields=ItemCounts,MediaType,DateCreated"
						+ "&StartIndex=" + startIndex + "&Limit=" + PAGE_SIZE);
				JsonNode itemArray = page.path("Items");
				if (!itemArray.isArray() || itemArray.isEmpty())
					break;
				for (JsonNode item : itemArray) {
					String itemId = item.path("Id").asText(null);
					if (itemId == null || itemId.isBlank())
						continue;
					results.add(new WatchedRecord(userId, userName, itemId,
							item.path("Name").asText(""), item.path("Type").asText(""),
							item.path("SeriesName").asText(null),
							nullableInt(item.path("ParentIndexNumber")),
							nullableInt(item.path("IndexNumber")), now,
							parseInstant(item.path("DateCreated"))));
				}
				startIndex += itemArray.size();
				int total = page.path("TotalRecordCount").asInt(0);
				if (startIndex >= total)
					break;
			}
		}
		return List.copyOf(results);
	}

	/**
	 * Wandelt einen JSON-Knoten in eine Ganzzahl um.
	 *
	 * @param node JSON-Knoten, darf fehlen oder null sein
	 * @return Ganzzahl oder {@code null}, wenn kein gültiger Int vorliegt
	 */
	private static Integer nullableInt(JsonNode node) {
		return node.isMissingNode() || node.isNull() || !node.canConvertToInt() ? null : node.asInt();
	}

	/**
	 * Wandelt den Jellyfin-Wert {@code DateCreated} in einen {@link Instant} um.
	 *
	 * @param node JSON-Knoten mit ISO-8601-Zeitstempel, darf fehlen oder null sein
	 * @return Zeitpunkt oder {@code null}, wenn der Wert fehlt oder ungültig ist
	 */
	private static Instant parseInstant(JsonNode node) {
		if (node.isMissingNode() || node.isNull() || node.asText("").isBlank())
			return null;
		try {
			return Instant.parse(node.asText());
		} catch (DateTimeException e) {
			return null;
		}
	}
}
