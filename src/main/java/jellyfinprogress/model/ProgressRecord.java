package jellyfinprogress.model;

import java.time.Instant;

/** Latest observation of an item for a Jellyfin user. */
public record ProgressRecord(String userId, String userName, String itemId, String itemName, long positionTicks,
		boolean paused, Instant observedAt) {
	public ProgressRecord {
		if (userId == null || userId.isBlank())
			throw new IllegalArgumentException("userId is required");
		if (itemId == null || itemId.isBlank())
			throw new IllegalArgumentException("itemId is required");
		if (positionTicks < 0)
			throw new IllegalArgumentException("positionTicks must not be negative");
		if (observedAt == null)
			throw new IllegalArgumentException("observedAt is required");
	}

	public String key() {
		return userId + ":" + itemId;
	}
}
