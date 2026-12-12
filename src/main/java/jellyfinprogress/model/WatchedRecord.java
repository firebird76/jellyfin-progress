package jellyfinprogress.model;

import java.time.Instant;

/**
 * Ein als "gesehen" erkannter Inhalt (Film oder Episode). Wird nur einmal
 * angelegt und danach nie mehr verändert oder gelöscht.
 */
public record WatchedRecord(String userId, String userName, String itemId, String itemName, String itemType,
		Instant firstSeenAt) {

	public WatchedRecord {
		if (userId == null || userId.isBlank())
			throw new IllegalArgumentException("userId darf nicht leer sein");
		if (itemId == null || itemId.isBlank())
			throw new IllegalArgumentException("itemId darf nicht leer sein");
		if (firstSeenAt == null)
			throw new IllegalArgumentException("firstSeenAt darf nicht null sein");
	}

	public String key() {
		return userId + ":" + itemId;
	}
}
