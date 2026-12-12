package jellyfinprogress.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jellyfinprogress.model.ProgressRecord;
import jellyfinprogress.model.WatchedRecord;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Pollt Jellyfin's GET /Sessions endpoint. */
public final class HttpJellyfinClient implements JellyfinClient {
	private static final long TICKS_PER_SECOND = 10_000_000L;
	private final String baseUrl, token;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final ObjectMapper mapper = new ObjectMapper();

	public HttpJellyfinClient(String serverUrl, String token) {
		this.baseUrl = serverUrl;
		this.token = token;
	}

	private HttpRequest.Builder authorizedGet(String url) {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET()
				.header("Accept", "application/json");
		if (!token.isBlank())
			b.header("Authorization", "MediaBrowser Token=\"" + token + "\"");
		return b;
	}

	private JsonNode getJson(String url) throws IOException, InterruptedException {
		HttpResponse<String> response = http.send(authorizedGet(url).build(), HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() < 200 || response.statusCode() >= 300)
			throw new IOException("Jellyfin " + url + " antwortete mit HTTP " + response.statusCode());
		return mapper.readTree(response.body());
	}

	@Override
	public List<ProgressRecord> activeProgress() throws IOException, InterruptedException {
		JsonNode root = getJson(baseUrl + "/Sessions");
		List<ProgressRecord> results = new ArrayList<>();
		Instant now = Instant.now();
		if (root == null || !root.isArray())
			return results;
		for (JsonNode session : root) {
			JsonNode item = session.path("NowPlayingItem");
			JsonNode user = session.path("UserId");
			JsonNode itemId = item.path("Id");
			if (item.isMissingNode() || item.isNull() || user.isMissingNode() || itemId.isMissingNode())
				continue;
			JsonNode ticks = session.path("PlayState").path("PositionTicks");
			long position = ticks.canConvertToLong() ? Math.max(0, ticks.asLong()) : 0;
			boolean paused = session.path("PlayState").path("IsPaused").asBoolean(false);
			results.add(new ProgressRecord(user.asText(), session.path("UserName").asText(null), itemId.asText(),
					item.path("Name").asText(""), position, paused, now));
		}
		return List.copyOf(results);
	}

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
			JsonNode items = getJson(baseUrl + "/Users/" + userId
					+ "/Items?IsPlayed=true&Recursive=true&Fields=ItemCounts,MediaType");
			JsonNode itemArray = items.path("Items");
			if (!itemArray.isArray())
				continue;
			for (JsonNode item : itemArray) {
				String itemId = item.path("Id").asText(null);
				if (itemId == null || itemId.isBlank())
					continue;
				results.add(new WatchedRecord(userId, userName, itemId,
						item.path("Name").asText(""), item.path("Type").asText(""),
						item.path("SeriesName").asText(null),
						nullableInt(item.path("ParentIndexNumber")),
						nullableInt(item.path("IndexNumber")), now));
			}
		}
		return List.copyOf(results);
	}

	private static Integer nullableInt(JsonNode node) {
		return node.isMissingNode() || node.isNull() || !node.canConvertToInt() ? null : node.asInt();
	}

	public static double ticksToSeconds(long ticks) {
		return ticks / (double) TICKS_PER_SECOND;
	}
}
