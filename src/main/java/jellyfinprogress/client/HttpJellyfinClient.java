package jellyfinprogress.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import jellyfinprogress.model.ProgressRecord;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Polls Jellyfin's GET /Sessions endpoint. */
public final class HttpJellyfinClient implements JellyfinClient {
	private static final long TICKS_PER_SECOND = 10_000_000L;
	private final String endpoint, token;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private final ObjectMapper mapper = new ObjectMapper();

	public HttpJellyfinClient(String serverUrl, String token) {
		this.endpoint = serverUrl + "/Sessions";
		this.token = token;
	}

	@Override
	public List<ProgressRecord> activeProgress() throws IOException, InterruptedException {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(20)).GET()
				.header("Accept", "application/json");
		if (!token.isBlank())
			b.header("Authorization", "MediaBrowser Token=\"" + token + "\"");
		HttpResponse<String> response = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() < 200 || response.statusCode() >= 300)
			throw new IOException("Jellyfin /Sessions antwortete mit HTTP " + response.statusCode());
		JsonNode root = mapper.readTree(response.body());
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

	public static double ticksToSeconds(long ticks) {
		return ticks / (double) TICKS_PER_SECOND;
	}
}
