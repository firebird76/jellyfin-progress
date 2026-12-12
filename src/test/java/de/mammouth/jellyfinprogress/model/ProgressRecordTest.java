package de.mammouth.jellyfinprogress.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import jellyfinprogress.model.ProgressRecord;

class ProgressRecordTest {

    private static final Instant NOW = Instant.parse("2026-12-12T15:00:00Z");

    @Test
    void keyCombinesUserAndItem() {
        assertEquals("u1:i1", new ProgressRecord("u1", "n", "i1", "m", 0L, false, NOW).key());
    }

    @Test
    void rejectsBlankUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProgressRecord(" ", "n", "i1", "m", 0L, false, NOW));
    }

    @Test
    void rejectsNullItemId() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProgressRecord("u1", "n", null, "m", 0L, false, NOW));
    }

    @Test
    void rejectsNegativePosition() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProgressRecord("u1", "n", "i1", "m", -1L, false, NOW));
    }

    @Test
    void rejectsNullObservedAt() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProgressRecord("u1", "n", "i1", "m", 0L, false, null));
    }
}
