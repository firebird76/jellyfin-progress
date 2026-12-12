package jellyfinprogress.sync;

import java.io.IOException;

import jellyfinprogress.model.ProgressRecord;

/**
 * Extension point only: implement an explicitly authorized target integration
 * here.
 */
public interface ExternalProgressSync {
	void synchronize(ProgressRecord progress) throws IOException;
}
