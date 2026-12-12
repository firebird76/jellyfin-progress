package jellyfinprogress.store;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.WatchedRecord;

/**
 * Dauerhafter Speicher für als „gesehen" markierte Inhalte. Einträge werden nur
 * hinzugefügt, nie aktualisiert oder gelöscht.
 */
public interface WatchedStore {

	/**
	 * Markiert einen Inhalt als gesehen. Bereits vorhandene Einträge bleiben
	 * unverändert.
	 */
	void markWatched(WatchedRecord record) throws IOException;

	/** Liefert alle gespeicherten „gesehen"-Einträge. */
	List<WatchedRecord> all() throws IOException;
}
