package jellyfinprogress.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Ein dauerhaft als „gesehen" markierter Inhalt (Film oder Episode).
 * Wird nur einmal angelegt und danach nie mehr verändert oder gelöscht.
 */
public record WatchedRecord(String userId, String userName, String itemId,
							String itemName, String itemType, String seriesName,
							Instant firstSeenAt) {

	public WatchedRecord {
		Objects.requireNonNull(userId, "userId darf nicht null sein");
		Objects.requireNonNull(itemId, "itemId darf nicht null sein");
		if (userId.isBlank())
			throw new IllegalArgumentException("userId darf nicht leer sein");
		if (itemId.isBlank())
			throw new IllegalArgumentException("itemId darf nicht leer sein");
		Objects.requireNonNull(firstSeenAt, "firstSeenAt darf nicht null sein");
	}

	/** Eindeutiger Schlüssel pro Benutzer und Inhalt. */
	public String key() {
		return userId + ":" + itemId;
	}
}
