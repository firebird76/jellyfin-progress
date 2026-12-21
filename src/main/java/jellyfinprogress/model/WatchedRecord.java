package jellyfinprogress.model;

import java.time.Instant;

/**
 * Ein dauerhaft als „gesehen" markierter Inhalt (Film oder Episode).
 * Wird nur einmal angelegt und danach nie mehr verändert oder gelöscht.
 *
 * @param userId            Jellyfin-Benutzer-ID (nicht leer)
 * @param userName          Anzeigename des Benutzers
 * @param itemId            Jellyfin-Item-ID (nicht leer)
 * @param itemName          Titel des Inhalts
 * @param itemType          Typ des Inhalts (z. B. Movie, Episode)
 * @param seriesName        Name der Serie, sofern vorhanden
 * @param seasonNumber      Staffelnummer, sofern vorhanden
 * @param episodeNumber     Episodennummer, sofern vorhanden
 * @param firstSeenAt       Zeitpunkt der ersten Erfassung (nicht null)
 * @param addedToJellyfinAt Zeitpunkt, zu dem der Inhalt laut Jellyfin
 *                          (DateCreated) hinzugefügt wurde; kann null sein,
 *                          wenn Jellyfin keinen Wert liefert
 */
public record WatchedRecord(String userId, String userName, String itemId,
							String itemName, String itemType, String seriesName,
							Integer seasonNumber, Integer episodeNumber,
							Instant firstSeenAt, Instant addedToJellyfinAt) {

	/**
	 * Prüft die Pflichtfelder. {@code addedToJellyfinAt} ist optional.
	 *
	 * @throws IllegalArgumentException wenn {@code userId}, {@code itemId}
	 *         oder {@code firstSeenAt} fehlen bzw. leer sind
	 */
	public WatchedRecord {
		if (userId == null)
			throw new IllegalArgumentException("userId darf nicht null sein");
		if (itemId == null)
			throw new IllegalArgumentException("itemId darf nicht null sein");
		if (userId.isBlank())
			throw new IllegalArgumentException("userId darf nicht leer sein");
		if (itemId.isBlank())
			throw new IllegalArgumentException("itemId darf nicht leer sein");
		if (firstSeenAt == null)
			throw new IllegalArgumentException("firstSeenAt darf nicht null sein");
	}

	/**
	 * Eindeutiger Schlüssel pro Benutzer und Inhalt.
	 *
	 * @return Schlüssel im Format {@code userId:itemId}
	 */
	public String key() {
		return userId + ":" + itemId;
	}
}
