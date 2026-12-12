package jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class WatchedRecordTest {

	private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

	@Test
	void keyKombiniertUserUndItem() {
		var r = new WatchedRecord("u1", "Anna", "i1", "Film", "Movie", null, NOW);
		assertEquals("u1:i1", r.key());
	}

	@Test
	void seriennameWirdGespeichert() {
		var r = new WatchedRecord("u1", "Anna", "e1", "Folge 1", "Episode", "Meine Serie", NOW);
		assertEquals("Meine Serie", r.seriesName());
	}

	@Test
	void leereUserIdWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord(" ", "Anna", "i1", "Film", "Movie", null, NOW));
	}

	@Test
	void leereItemIdWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "Anna", "", "Film", "Movie", null, NOW));
	}
}
