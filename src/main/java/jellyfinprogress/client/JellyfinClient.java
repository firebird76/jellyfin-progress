package jellyfinprogress.client;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.WatchedRecord;

public interface JellyfinClient {

	/** Alle als gesehen markierten Filme und Episoden aller Benutzer. */
	List<WatchedRecord> playedItems() throws IOException, InterruptedException;
}
