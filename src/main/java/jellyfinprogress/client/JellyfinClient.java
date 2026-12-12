package jellyfinprogress.client;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.ProgressRecord;
import jellyfinprogress.model.WatchedRecord;

public interface JellyfinClient {
	List<ProgressRecord> activeProgress() throws IOException, InterruptedException;

	/** Alle als gesehen markierten Filme und Episoden aller Benutzer. */
	List<WatchedRecord> playedItems() throws IOException, InterruptedException;
}
