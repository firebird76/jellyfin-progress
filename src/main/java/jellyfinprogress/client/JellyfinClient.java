package jellyfinprogress.client;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.ProgressRecord;

public interface JellyfinClient {
	List<ProgressRecord> activeProgress() throws IOException, InterruptedException;
}
