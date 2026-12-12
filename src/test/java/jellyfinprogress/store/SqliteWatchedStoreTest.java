package jellyfinprogress.store;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jellyfinprogress.model.WatchedRecord;

class SqliteWatchedStoreTest {

	@TempDir
	Path dir;

	private static final Instant T1 = Instant.parse("2026-12-01T10:00:00Z");
	private static final Instant T2 = Instant.parse("2026-12-12T10:00:00Z");

	@Test
	void ersterEintragWirdGespeichert() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals("Film A", all.get(0).itemName());
		assertEquals("Movie", all.get(0).itemType());
	}

	@Test
	void seriennameWirdBeiEpisodenGespeichert() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1, T1));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals("Episode", all.get(0).itemType());
		assertEquals("Meine Serie", all.get(0).seriesName());
	}

	@Test
	void staffelUndFolgeWerdenGespeichert() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5, T1));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals(2, all.get(0).seasonNumber());
		assertEquals(5, all.get(0).episodeNumber());
	}

	@Test
	void staffelUndFolgeBeiFilmenNull() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1));
		var all = store.all();
		assertNull(all.get(0).seasonNumber());
		assertNull(all.get(0).episodeNumber());
	}

	@Test
	void erneutesMarkierenAendertFirstSeenAtNicht() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1));
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T2));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals(T1, all.get(0).firstSeenAt());
	}

	@Test
	void eintraegeBleibenNachReopenErhalten() throws Exception {
		var db = dir.resolve("watched.db");
		var store = new SqliteWatchedStore(db);
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1));
		// „Neuer" Store auf derselben Datei simuliert Neustart
		var store2 = new SqliteWatchedStore(db);
		assertEquals(1, store2.all().size());
	}

	@Test
	void verschiedeneBenutzerSindGetrennt() throws Exception {
		var store = new SqliteWatchedStore(dir.resolve("watched.db"));
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1));
		store.markWatched(new WatchedRecord("u2", "Ben", "m1", "Film A", "Movie", null, null, null, T1));
		assertEquals(2, store.all().size());
	}

	@Test
	void migrationBestehenderDatenbankFuegtSpaltenHinzu() throws Exception {
		var db = dir.resolve("old.db");
		// Alte Datenbank ohne season_number/episode_number simulieren
		try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath());
				var s = c.createStatement()) {
			s.executeUpdate("""
					CREATE TABLE watched (
						user_id TEXT NOT NULL, item_id TEXT NOT NULL, user_name TEXT,
						item_name TEXT, item_type TEXT, series_name TEXT, first_seen_at TEXT NOT NULL,
						PRIMARY KEY (user_id, item_id))""");
			s.executeUpdate("INSERT INTO watched VALUES ('u1','m1','Anna','Film A','Movie',NULL,'2026-12-01T10:00:00Z')");
		}
		var store = new SqliteWatchedStore(db);
		var all = store.all();
		assertEquals(1, all.size());
		assertNull(all.get(0).seasonNumber());
		assertNull(all.get(0).episodeNumber());
	}
}
