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
 * Speichert gesehene Inhalte in einer eigenen SQLite-Tabelle. Einträge werden
 * per INSERT OR IGNORE geschrieben und nie gelöscht oder aktualisiert.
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
				    user_id       TEXT NOT NULL,
				    item_id       TEXT NOT NULL,
				    user_name     TEXT,
				    item_name     TEXT,
				    item_type     TEXT,
				    first_seen_at TEXT NOT NULL,
				    PRIMARY KEY (user_id, item_id)
				)""");
		} catch (SQLException e) {
			throw new IOException("Datenbank konnte nicht initialisiert werden", e);
		}
	}

	@Override
	public synchronized void markWatched(WatchedRecord r) throws IOException {
		String sql = """
			INSERT OR IGNORE INTO watched (user_id, item_id, user_name, item_name, item_type, first_seen_at)
			VALUES (?, ?, ?, ?, ?, ?)""";
		try (Connection c = DriverManager.getConnection(url); PreparedStatement ps = c.prepareStatement(sql)) {
			ps.setString(1, r.userId());
			ps.setString(2, r.itemId());
			ps.setString(3, r.userName());
			ps.setString(4, r.itemName());
			ps.setString(5, r.itemType());
			ps.setString(6, r.firstSeenAt().toString());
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
						Instant.parse(rs.getString("first_seen_at"))));
			}
		} catch (SQLException e) {
			throw new IOException("Lesen fehlgeschlagen", e);
		}
		return List.copyOf(result);
	}
}
