package jellyfinprogress.store;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.WatchedRecord;

/**
 * Speicher für als "gesehen" markierte Inhalte. Einträge werden nur
 * hinzugefügt (INSERT OR IGNORE) und niemals gelöscht, damit sie auch nach dem
 * Löschen in Jellyfin erhalten bleiben.
 */
public interface WatchedStore {
	void markWatched(WatchedRecord record) throws IOException;

	List<WatchedRecord> all() throws IOException;
}
