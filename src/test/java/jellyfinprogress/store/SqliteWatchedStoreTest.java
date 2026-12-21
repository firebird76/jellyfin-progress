package jellyfinprogress.store;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jellyfinprogress.model.WatchedRecord;

/**
 * Tests für {@link SqliteWatchedStore}. Zusammengeführt aus den bisherigen
 * Testklassen; deckt Speichern, Lesen, Idempotenz, Persistenz über Neustarts,
 * Schema-Migration sowie das optionale Feld {@code addedToJellyfinAt} ab.
 *
 * <p>Parameterreihenfolge von {@link WatchedRecord}: ..., seasonNumber,
 * episodeNumber, <b>firstSeenAt</b>, <b>addedToJellyfinAt</b>.
 */
class SqliteWatchedStoreTest {

	@TempDir
	Path tempDir;

	private static final Instant T1 = Instant.parse("2026-12-01T10:00:00Z");
	private static final Instant T2 = Instant.parse("2026-12-12T10:00:00Z");
	private static final Instant ADDED = Instant.parse("2026-12-05T08:30:00Z");

	private SqliteWatchedStore store;

	@BeforeEach
	void setUp() throws Exception {
		store = new SqliteWatchedStore(tempDir.resolve("watched.db"));
	}

	/**
	 * Erzeugt einen Film-Datensatz für Tests.
	 *
	 * @param userId Benutzer-ID
	 * @param itemId Item-ID
	 * @param seenAt Zeitpunkt des ersten Erkennens
	 * @return neuer Datensatz ohne Serieninfos und ohne addedToJellyfinAt
	 */
	private WatchedRecord film(String userId, String itemId, Instant seenAt) {
		return new WatchedRecord(userId, "User-" + userId, itemId, "Item-" + itemId, "Movie", null, null, null,
				seenAt, null);
	}

	/** Ein gespeicherter Eintrag wird mit Name und Typ zurückgegeben. */
	@Test
	void ersterEintragWirdGespeichert() throws Exception {
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1, null));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals("Film A", all.get(0).itemName());
		assertEquals("Movie", all.get(0).itemType());
	}

	/** Der Serienname wird bei Episoden gespeichert. */
	@Test
	void seriennameWirdBeiEpisodenGespeichert() throws Exception {
		store.markWatched(new WatchedRecord("u1", "Anna", "e1", "Folge 1", "Episode", "Meine Serie", 1, 1, T1, null));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals("Episode", all.get(0).itemType());
		assertEquals("Meine Serie", all.get(0).seriesName());
	}

	/** Staffel- und Folgennummer werden gespeichert. */
	@Test
	void staffelUndFolgeWerdenGespeichert() throws Exception {
		store.markWatched(new WatchedRecord("u1", "Anna", "e1", "Folge 5", "Episode", "Meine Serie", 2, 5, T1, null));
		var all = store.all();
		assertEquals(1, all.size());
		assertEquals(2, all.get(0).seasonNumber());
		assertEquals(5, all.get(0).episodeNumber());
	}

	/** Bei Filmen bleiben Staffel und Folge null. */
	@Test
	void staffelUndFolgeBeiFilmenNull() throws Exception {
		store.markWatched(film("u1", "m1", T1));
		var all = store.all();
		assertNull(all.get(0).seasonNumber());
		assertNull(all.get(0).episodeNumber());
	}

	/** Erneutes Markieren erzeugt kein Duplikat und ändert firstSeenAt nicht. */
	@Test
	void erneutesMarkierenDupliziertNichtUndAendertFirstSeenAtNicht() throws Exception {
		store.markWatched(film("u1", "m1", T1));
		store.markWatched(film("u1", "m1", T2));
		var all = store.all();
		assertEquals(1, all.size(), "erneutes Markieren darf keinen Duplikat-Eintrag erzeugen");
		assertEquals(T1, all.get(0).firstSeenAt(), "firstSeenAt muss beim ersten Erkennen stehen bleiben");
	}

	/** Einträge bleiben nach dem Öffnen einer neuen Store-Instanz erhalten. */
	@Test
	void eintraegeBleibenNachReopenErhalten() throws Exception {
		var db = tempDir.resolve("reopen.db");
		new SqliteWatchedStore(db).markWatched(film("u1", "m1", T1));
		// Neuer Store auf derselben Datei simuliert einen Neustart
		var reopened = new SqliteWatchedStore(db);
		assertEquals(1, reopened.all().size());
		assertEquals("u1:m1", reopened.all().get(0).key());
	}

	/** Unterschiedliche Benutzer bzw. Items sind getrennte Datensätze. */
	@Test
	void verschiedeneBenutzerUndItemsSindGetrennt() throws Exception {
		store.markWatched(film("u1", "i1", Instant.now()));
		store.markWatched(film("u1", "i2", Instant.now()));
		store.markWatched(film("u2", "i1", Instant.now()));
		assertEquals(3, store.all().size());
	}

	/** Fehlende Verzeichnisse werden beim Anlegen des Stores erzeugt. */
	@Test
	void legtFehlendeVerzeichnisseAn() throws Exception {
		Path db = tempDir.resolve("sub/dir/deep.db");
		new SqliteWatchedStore(db).markWatched(film("u1", "i1", Instant.now()));
		assertTrue(Files.exists(db));
	}

	/** Alte Datenbank ohne neue Spalten wird migriert, Altdaten bleiben lesbar. */
	@Test
	void migrationBestehenderDatenbankFuegtSpaltenHinzu() throws Exception {
		var db = tempDir.resolve("old.db");
		// Alte Datenbank ohne season_number/episode_number/added_to_jellyfin_at simulieren
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db.toAbsolutePath());
				Statement s = c.createStatement()) {
			s.executeUpdate("""
					CREATE TABLE watched (
						user_id TEXT NOT NULL, item_id TEXT NOT NULL, user_name TEXT,
						item_name TEXT, item_type TEXT, series_name TEXT, first_seen_at TEXT NOT NULL,
						PRIMARY KEY (user_id, item_id))""");
			s.executeUpdate("INSERT INTO watched VALUES ('u1','m1','Anna','Film A','Movie',NULL,'2026-12-01T10:00:00Z')");
		}
		var all = new SqliteWatchedStore(db).all();
		assertEquals(1, all.size());
		assertNull(all.get(0).seasonNumber());
		assertNull(all.get(0).episodeNumber());
		assertNull(all.get(0).addedToJellyfinAt());
	}

	/** addedToJellyfinAt wird gespeichert und wieder korrekt gelesen. */
	@Test
	void addedToJellyfinAtWirdGespeichertUndGelesen() throws Exception {
		store.markWatched(new WatchedRecord("u1", "Anna", "m1", "Film A", "Movie", null, null, null, T1, ADDED));
		List<WatchedRecord> all = store.all();
		assertEquals(1, all.size());
		assertEquals(ADDED, all.get(0).addedToJellyfinAt());
		assertEquals(T1, all.get(0).firstSeenAt());
	}

	/** Ein null-Wert für addedToJellyfinAt bleibt null. */
	@Test
	void addedToJellyfinAtNullBleibtNull() throws Exception {
		store.markWatched(film("u1", "m1", T1));
		assertNull(store.all().get(0).addedToJellyfinAt());
	}
}
