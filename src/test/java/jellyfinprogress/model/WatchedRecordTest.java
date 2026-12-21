package jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/**
 * Tests für das Modell {@link WatchedRecord}.
 */
class WatchedRecordTest {

	private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

	/**
	 * Prüft, dass der Schlüssel aus Benutzer und Item besteht.
	 */
	@Test
	void keyKombiniertUserUndItem() {
		var r = new WatchedRecord("u1", "Anna", "i1", "Film", "Movie", null, null, null, NOW, null);
		assertEquals("u1:i1", r.key());
	}

	/**
	 * Prüft, dass der Seriennamen gespeichert wird.
	 */
	@Test
	void seriennameWirdGespeichert() {
		var r = new WatchedRecord("u1", "Anna", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1, NOW, null);
		assertEquals("Meine Serie", r.seriesName());
	}

	/**
	 * Prüft, dass Staffel und Folge gespeichert werden.
	 */
	@Test
	void staffelUndFolgeWerdenGespeichert() {
		var r = new WatchedRecord("u1", "Anna", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5, NOW, null);
		assertEquals(2, r.seasonNumber());
		assertEquals(5, r.episodeNumber());
	}

	/**
	 * Prüft, dass Staffel und Folge bei Filmen {@code null} sind.
	 */
	@Test
	void staffelUndFolgeBeiFilmenNull() {
		var r = new WatchedRecord("u1", "Anna", "i1", "Film", "Movie", null, null, null, NOW, null);
		assertNull(r.seasonNumber());
		assertNull(r.episodeNumber());
	}

	/**
	 * Prüft, dass ein Hinzufügedatum gespeichert wird, wenn es vorhanden ist.
	 */
	@Test
	void addedToJellyfinAtWirdGespeichert() {
		var r = new WatchedRecord("u1", "Anna", "i1", "Film", "Movie", null, null, null, NOW, NOW);
		assertEquals(NOW, r.addedToJellyfinAt());
	}

	/**
	 * Prüft, dass eine leere Benutzer-ID eine Ausnahme auslöst.
	 */
	@Test
	void leereUserIdWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord(" ", "Anna", "i1", "Film", "Movie", null, null, null, NOW, null));
	}

	/**
	 * Prüft, dass eine leere Item-ID eine Ausnahme auslöst.
	 */
	@Test
	void leereItemIdWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "Anna", "", "Film", "Movie", null, null, null, NOW, null));
	}

	/**
	 * Prüft, dass eine {@code null}-Item-ID eine Ausnahme auslöst.
	 */
	@Test
	void nullItemIdWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "Anna", null, "Film", "Movie", null, null, null, NOW, null));
	}

	/**
	 * Prüft, dass ein fehlendes {@code firstSeenAt} eine Ausnahme auslöst.
	 */
	@Test
	void nullFirstSeenAtWirftException() {
		assertThrows(IllegalArgumentException.class,
				() -> new WatchedRecord("u1", "Anna", "i1", "Film", "Movie", null, null, null, null, null));
	}
}
