package de.mammouth.jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import jellyfinprogress.model.WatchedRecord;

class WatchedRecordTest {

	private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

	@Test
	void keyCombinesUserAndItem() {
		assertEquals("u1:i1", new WatchedRecord("u1", "n", "i1", "Film", "Movie", null, null, null, NOW).key());
	}

	@Test
	void seriesNameIsStoredForEpisodes() {
		var r = new WatchedRecord("u1", "n", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1, NOW);
		assertEquals("Meine Serie", r.seriesName());
	}

	@Test
	void seasonAndEpisodeNumbersAreStored() {
		var r = new WatchedRecord("u1", "n", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5, NOW);
		assertEquals(2, r.seasonNumber());
		assertEquals(5, r.episodeNumber());
	}

	@Test
	void rejectsBlankUserId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord(" ", "n", "i1", "Film", "Movie", null, null, null, NOW));
	}

	@Test
	void rejectsNullItemId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", null, "Film", "Movie", null, null, null, NOW));
	}

	@Test
	void rejectsNullFirstSeenAt() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", "i1", "Film", "Movie", null, null, null, null));
	}
}
