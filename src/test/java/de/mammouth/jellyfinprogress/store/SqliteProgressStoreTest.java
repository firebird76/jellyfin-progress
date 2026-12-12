package de.mammouth.jellyfinprogress.store;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import jellyfinprogress.model.ProgressRecord;
import jellyfinprogress.store.SqliteProgressStore;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteProgressStoreTest {

    @TempDir
    Path tempDir;

    private SqliteProgressStore store;

    @BeforeEach
    void setUp() throws Exception {
        store = new SqliteProgressStore(tempDir.resolve("test.db"));
    }

    private ProgressRecord record(String userId, String itemId, long ticks, boolean paused) {
        return new ProgressRecord(userId, "User-" + userId, itemId, "Item-" + itemId,
                ticks, paused, Instant.parse("2026-12-12T15:00:00Z"));
    }

    @Test
    void upsertInsertsNewRecord() throws Exception {
        store.upsert(record("u1", "i1", 1000L, false));

        List<ProgressRecord> all = store.all();
        assertEquals(1, all.size());
        ProgressRecord r = all.get(0);
        assertEquals("u1", r.userId());
        assertEquals("i1", r.itemId());
        assertEquals(1000L, r.positionTicks());
        assertFalse(r.paused());
    }

    @Test
    void upsertUpdatesExistingRecordOnConflict() throws Exception {
        store.upsert(record("u1", "i1", 1000L, false));
        store.upsert(record("u1", "i1", 5000L, true));

        List<ProgressRecord> all = store.all();
        assertEquals(1, all.size(), "Upsert darf keinen zweiten Datensatz anlegen");
        assertEquals(5000L, all.get(0).positionTicks());
        assertTrue(all.get(0).paused());
    }

    @Test
    void upsertAllowsRewindToLowerPosition() throws Exception {
        store.upsert(record("u1", "i1", 9000L, false));
        store.upsert(record("u1", "i1", 1000L, false));

        assertEquals(1000L, store.all().get(0).positionTicks());
    }

    @Test
    void differentUsersOrItemsAreSeparateRecords() throws Exception {
        store.upsert(record("u1", "i1", 100L, false));
        store.upsert(record("u1", "i2", 200L, false));
        store.upsert(record("u2", "i1", 300L, false));

        assertEquals(3, store.all().size());
    }

    @Test
    void allReturnsRecordsOrderedByUserAndItem() throws Exception {
        store.upsert(record("u2", "i1", 1L, false));
        store.upsert(record("u1", "i2", 2L, false));
        store.upsert(record("u1", "i1", 3L, false));

        List<ProgressRecord> all = store.all();
        assertEquals("u1:i1", all.get(0).key());
        assertEquals("u1:i2", all.get(1).key());
        assertEquals("u2:i1", all.get(2).key());
    }

    @Test
    void dataSurvivesReopen() throws Exception {
        Path db = tempDir.resolve("persist.db");
        new SqliteProgressStore(db).upsert(record("u1", "i1", 42L, false));

        SqliteProgressStore reopened = new SqliteProgressStore(db);
        assertEquals(42L, reopened.all().get(0).positionTicks());
    }

    @Test
    void createsParentDirectoriesIfMissing() throws Exception {
        Path db = tempDir.resolve("sub/dir/deep.db");
        SqliteProgressStore s = new SqliteProgressStore(db);
        s.upsert(record("u1", "i1", 1L, false));
        assertTrue(Files.exists(db));
    }
}
