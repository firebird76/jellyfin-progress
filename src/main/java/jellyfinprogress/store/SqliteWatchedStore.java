package jellyfinprogress.store;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jellyfinprogress.model.WatchedRecord;

/**
 * Speichert als „gesehen" markierte Inhalte dauerhaft in einer
 * SQLite-Datenbank. Es wird ausschließlich INSERT OR IGNORE verwendet – einmal
 * gesehene Inhalte bleiben erhalten, auch wenn sie in Jellyfin später gelöscht
 * werden.
 */
public final class SqliteWatchedStore implements WatchedStore {
	private final String url;

	/**
	 * Öffnet bzw. erstellt die Datenbank und führt die Schema-Migration durch.
	 *
	 * @param dbFile Pfad zur SQLite-Datei; fehlende Verzeichnisse werden angelegt
	 * @throws IOException wenn die Datenbank nicht initialisiert werden kann
	 */
	public SqliteWatchedStore(Path dbFile) throws IOException {
		Path abs = dbFile.toAbsolutePath();
		if (abs.getParent() != null)
			Files.createDirectories(abs.getParent());
		this.url = "jdbc:sqlite:" + abs;
		try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
			s.executeUpdate("""
					CREATE TABLE IF NOT EXISTS watched (
						user_id              TEXT NOT NULL,
						item_id              TEXT NOT NULL,
						user_name            TEXT,
						item_name            TEXT,
						item_type            TEXT,
						series_name          TEXT,
						season_number        INTEGER,
						episode_number       INTEGER,
						first_seen_at        TEXT NOT NULL,
						added_to_jellyfin_at TEXT,
						PRIMARY KEY (user_id, item_id)
					)""");
			// Migration für bestehende Datenbanken ohne die neuen Spalten
			addColumnIfMissing(c, "season_number", "INTEGER");
			addColumnIfMissing(c, "episode_number", "INTEGER");
			addColumnIfMissing(c, "added_to_jellyfin_at", "TEXT");
		} catch (SQLException e) {
			throw new IOException("Datenbank konnte nicht initialisiert werden", e);
		}
	}

	/**
	 * Ergänzt eine Spalte, falls sie in einer bestehenden Tabelle fehlt.
	 *
	 * @param c      offene Verbindung
	 * @param column Spaltenname
	 * @param type   SQL-Datentyp der Spalte
	 * @throws SQLException bei Fehlern in der Datenbank
	 */
	private static void addColumnIfMissing(Connection c, String column, String type) throws SQLException {
		try (ResultSet rs = c.getMetaData().getColumns(null, null, "watched", column)) {
			if (!rs.next())
				try (Statement s = c.createStatement()) {
					s.executeUpdate("ALTER TABLE watched ADD COLUMN " + column + " " + type);
				}
		}
	}

	/**
	 * Speichert einen Eintrag; bereits vorhandene Einträge bleiben unverändert.
	 *
	 * @param r der zu speichernde Datensatz
	 * @throws IOException wenn das Speichern fehlschlägt
	 */
	@Override
	public synchronized void markWatched(WatchedRecord r) throws IOException {
		String sql = """
				INSERT OR IGNORE INTO watched (user_id, item_id, user_name, item_name, item_type, series_name, season_number, episode_number, first_seen_at, added_to_jellyfin_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""";
		try (Connection c = DriverManager.getConnection(url); PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, r.userId());
			ps.setString(2, r.itemId());
			ps.setString(3, r.userName());
			ps.setString(4, r.itemName());
			ps.setString(5, r.itemType());
			ps.setString(6, r.seriesName());
			ps.setObject(7, r.seasonNumber());
			ps.setObject(8, r.episodeNumber());
			ps.setString(9, r.firstSeenAt().toString());
			ps.setString(10, r.addedToJellyfinAt() == null ? null : r.addedToJellyfinAt().toString());
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IOException("Speichern fehlgeschlagen", e);
		}
	}

	/**
	 * Liest alle gespeicherten Einträge, sortiert nach Benutzer und Item.
	 *
	 * @return unveränderliche Liste der Datensätze
	 * @throws IOException wenn das Lesen fehlschlägt
	 */
	@Override
	public synchronized List<WatchedRecord> all() throws IOException {
		List<WatchedRecord> result = new ArrayList<>();
		try (Connection c = DriverManager.getConnection(url);
				Statement s = c.createStatement();
				ResultSet rs = s.executeQuery("SELECT * FROM watched ORDER BY user_id, item_id")) {
			while (rs.next()) {
				String added = rs.getString("added_to_jellyfin_at");
				result.add(new WatchedRecord(rs.getString("user_id"), rs.getString("user_name"),
						rs.getString("item_id"), rs.getString("item_name"), rs.getString("item_type"),
						rs.getString("series_name"), getNullableInt(rs, "season_number"),
						getNullableInt(rs, "episode_number"), Instant.parse(rs.getString("first_seen_at")),
						added == null ? null : Instant.parse(added)));
			}
		} catch (SQLException e) {
			throw new IOException("Lesen fehlgeschlagen", e);
		}
		return List.copyOf(result);
	}

	/**
	 * Liest eine Integer-Spalte, die auch NULL sein darf.
	 *
	 * @param rs     Ergebnismenge
	 * @param column Spaltenname
	 * @return Wert oder {@code null}
	 * @throws SQLException bei Lesefehlern
	 */
	private static Integer getNullableInt(ResultSet rs, String column) throws SQLException {
		int v = rs.getInt(column);
		return rs.wasNull() ? null : v;
	}
}
