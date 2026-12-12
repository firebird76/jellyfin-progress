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

	public SqliteWatchedStore(Path dbFile) throws IOException {
		Path abs = dbFile.toAbsolutePath();
		if (abs.getParent() != null)
			Files.createDirectories(abs.getParent());
		this.url = "jdbc:sqlite:" + abs;
		try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
			s.executeUpdate("""
					CREATE TABLE IF NOT EXISTS watched (
						user_id        TEXT NOT NULL,
						item_id        TEXT NOT NULL,
						user_name      TEXT,
						item_name      TEXT,
						item_type      TEXT,
						series_name    TEXT,
						season_number  INTEGER,
						episode_number INTEGER,
						first_seen_at  TEXT NOT NULL,
						PRIMARY KEY (user_id, item_id)
					)""");
			// Migration für bestehende Datenbanken ohne die neuen Spalten
			addColumnIfMissing(c, "season_number");
			addColumnIfMissing(c, "episode_number");
		} catch (SQLException e) {
			throw new IOException("Datenbank konnte nicht initialisiert werden", e);
		}
	}

	private static void addColumnIfMissing(Connection c, String column) throws SQLException {
		try (ResultSet rs = c.getMetaData().getColumns(null, null, "watched", column)) {
			if (!rs.next())
				try (Statement s = c.createStatement()) {
					s.executeUpdate("ALTER TABLE watched ADD COLUMN " + column + " INTEGER");
				}
		}
	}

	@Override
	public synchronized void markWatched(WatchedRecord r) throws IOException {
		String sql = """
				INSERT OR IGNORE INTO watched (user_id, item_id, user_name, item_name, item_type, series_name, season_number, episode_number, first_seen_at)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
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
			ps.executeUpdate();
		} catch (SQLException e) {
			throw new IOException("Speichern fehlgeschlagen", e);
		}
	}

	@Override
	public synchronized List<WatchedRecord> all() throws IOException {
		List<WatchedRecord> result = new ArrayList<>();
		try (Connection c = DriverManager.getConnection(url);
				Statement s = c.createStatement();
				ResultSet rs = s.executeQuery("SELECT * FROM watched ORDER BY user_id, item_id")) {
			while (rs.next()) {
				result.add(new WatchedRecord(rs.getString("user_id"), rs.getString("user_name"),
						rs.getString("item_id"), rs.getString("item_name"), rs.getString("item_type"),
						rs.getString("series_name"), getNullableInt(rs, "season_number"),
						getNullableInt(rs, "episode_number"), Instant.parse(rs.getString("first_seen_at"))));
			}
		} catch (SQLException e) {
			throw new IOException("Lesen fehlgeschlagen", e);
		}
		return List.copyOf(result);
	}

	private static Integer getNullableInt(ResultSet rs, String column) throws SQLException {
		int v = rs.getInt(column);
		return rs.wasNull() ? null : v;
	}
}
