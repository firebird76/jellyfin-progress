package de.mammouth.jellyfinprogress.store;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jellyfinprogress.model.WatchedRecord;
import jellyfinprogress.store.SqliteWatchedStore;

class SqliteWatchedStoreTest {

	@TempDir
	Path tempDir;

	private SqliteWatchedStore store;

	@BeforeEach
	void setUp() throws Exception {
		store = new SqliteWatchedStore(tempDir.resolve("watched.db"));
	}

	private WatchedRecord watched(String userId, String itemId, Instant seenAt) {
		return new WatchedRecord(userId, "User-" + userId, itemId, "Item-" + itemId, "Movie", null, null, null,
				seenAt);
	}

	@Test
	void markWatchedInsertsNewRecord() throws Exception {
		store.markWatched(watched("u1", "i1", Instant.parse("2026-12-01T10:00:00Z")));

		List<WatchedRecord> all = store.all();
		assertEquals(1, all.size());
		assertEquals("u1:i1", all.get(0).key());
		assertEquals("Movie", all.get(0).itemType());
	}

	@Test
	void seriesNameIsPersistedForEpisodes() throws Exception {
		store.markWatched(new WatchedRecord("u1", "User-u1", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1,
				Instant.parse("2026-12-01T10:00:00Z")));

		List<WatchedRecord> all = store.all();
		assertEquals(1, all.size());
		assertEquals("Episode", all.get(0).itemType());
		assertEquals("Meine Serie", all.get(0).seriesName());
	}

	@Test
	void seasonAndEpisodeNumbersArePersisted() throws Exception {
		store.markWatched(new WatchedRecord("u1", "User-u1", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5,
				Instant.parse("2026-12-01T10:00:00Z")));

		List<WatchedRecord> all = store.all();
		assertEquals(1, all.size());
		assertEquals(2, all.get(0).seasonNumber());
		assertEquals(5, all.get(0).episodeNumber());
	}

	@Test
	void remarkingDoesNotDuplicateOrChangeFirstSeenAt() throws Exception {
		store.markWatched(watched("u1", "i1", Instant.parse("2026-12-01T10:00:00Z")));
		store.markWatched(watched("u1", "i1", Instant.parse("2026-12-12T15:00:00Z")));

		List<WatchedRecord> all = store.all();
		assertEquals(1, all.size(), "erneutes Markieren darf keinen Duplikat-Eintrag erzeugen");
		assertEquals(Instant.parse("2026-12-01T10:00:00Z"), all.get(0).firstSeenAt(),
				"firstSeenAt muss beim ersten Erkennen stehen bleiben");
	}

	@Test
	void differentUsersOrItemsAreSeparateRecords() throws Exception {
		store.markWatched(watched("u1", "i1", Instant.now()));
		store.markWatched(watched("u1", "i2", Instant.now()));
		store.markWatched(watched("u2", "i1", Instant.now()));

		assertEquals(3, store.all().size());
	}

	@Test
	void entriesSurviveReopenAndRemainWhenNoLongerReported() throws Exception {
		Path db = tempDir.resolve("persist.db");
		new SqliteWatchedStore(db).markWatched(watched("u1", "i1", Instant.parse("2026-12-01T10:00:00Z")));

		// "Löschung in Jellyfin" = Eintrag taucht im Sync nicht mehr auf;
		// erneutes Öffnen ohne neuen Sync darf den Eintrag behalten
		SqliteWatchedStore reopened = new SqliteWatchedStore(db);
		assertEquals(1, reopened.all().size());
		assertEquals("u1:i1", reopened.all().get(0).key());
	}

	@Test
	void createsParentDirectoriesIfMissing() throws Exception {
		Path db = tempDir.resolve("sub/dir/deep.db");
		SqliteWatchedStore s = new SqliteWatchedStore(db);
		s.markWatched(watched("u1", "i1", Instant.now()));
		assertTrue(Files.exists(db));
	}
}
