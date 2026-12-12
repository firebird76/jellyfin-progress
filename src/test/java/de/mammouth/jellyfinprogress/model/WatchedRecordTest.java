package de.mammouth.jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import jellyfinprogress.model.WatchedRecord;

class WatchedRecordTest {

	private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

	@Test
	void keyCombinesUserAndItem() {
		assertEquals("u1:i1", new WatchedRecord("u1", "n", "i1", "Film", "Movie", NOW).key());
	}

	@Test
	void rejectsBlankUserId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord(" ", "n", "i1", "Film", "Movie", NOW));
	}

	@Test
	void rejectsNullItemId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", null, "Film", "Movie", NOW));
	}

	@Test
	void rejectsNullFirstSeenAt() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", "i1", "Film", "Movie", null));
	}
}
