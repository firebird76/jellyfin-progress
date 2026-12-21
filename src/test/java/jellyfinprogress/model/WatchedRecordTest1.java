package jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/**
 * Tests für {@link WatchedRecord} mit Fokus auf Schlüssel, Serien-/Episodendaten
 * und Validierung der Pflichtfelder. {@code addedToJellyfinAt} ist hier nicht
 * gesetzt (null), weil es optional ist.
 */
class WatchedRecordTest1 {

	private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

	/** Prüft, dass der Schlüssel aus Benutzer- und Item-ID zusammengesetzt wird. */
	@Test
	void keyCombinesUserAndItem() {
		assertEquals("u1:i1", new WatchedRecord("u1", "n", "i1", "Film", "Movie", null, null, null, NOW, null).key());
	}

	/** Prüft, dass der Seriename bei Episoden gespeichert wird. */
	@Test
	void seriesNameIsStoredForEpisodes() {
		var r = new WatchedRecord("u1", "n", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1, NOW, null);
		assertEquals("Meine Serie", r.seriesName());
	}

	/** Prüft, dass Staffel- und Episodennummer gespeichert werden. */
	@Test
	void seasonAndEpisodeNumbersAreStored() {
		var r = new WatchedRecord("u1", "n", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5, NOW, null);
		assertEquals(2, r.seasonNumber());
		assertEquals(5, r.episodeNumber());
	}

	/** Prüft, dass eine leere Benutzer-ID abgelehnt wird. */
	@Test
	void rejectsBlankUserId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord(" ", "n", "i1", "Film", "Movie", null, null, null, NOW, null));
	}

	/** Prüft, dass eine null-Item-ID abgelehnt wird. */
	@Test
	void rejectsNullItemId() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", null, "Film", "Movie", null, null, null, NOW, null));
	}

	/** Prüft, dass ein fehlender Erstzeitpunkt abgelehnt wird. */
	@Test
	void rejectsNullFirstSeenAt() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "n", "i1", "Film", "Movie", null, null, null, null, null));
	}
}
