package jellyfinprogress.store;

import java.io.IOException;
import java.util.List;

import jellyfinprogress.model.ProgressRecord;

public interface ProgressStore {
	void upsert(ProgressRecord progress) throws IOException;

	List<ProgressRecord> all() throws IOException;
}
