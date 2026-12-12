package jellyfinprogress.store;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jellyfinprogress.model.ProgressRecord;
import jellyfinprogress.store.ProgressStore;

/** Speichert den Wiedergabefortschritt in einer SQLite-Datenbank. */
public final class SqliteProgressStore implements ProgressStore {
    private final String url;

    public SqliteProgressStore(Path dbFile) throws IOException {
        Path abs = dbFile.toAbsolutePath();
        if (abs.getParent() != null) Files.createDirectories(abs.getParent());
        this.url = "jdbc:sqlite:" + abs;
        try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS progress (
                    user_id        TEXT NOT NULL,
                    item_id        TEXT NOT NULL,
                    user_name      TEXT,
                    item_name      TEXT,
                    position_ticks INTEGER NOT NULL,
                    paused         INTEGER NOT NULL,
                    observed_at    TEXT NOT NULL,
                    PRIMARY KEY (user_id, item_id)
                )""");
        } catch (SQLException e) {
            throw new IOException("Datenbank konnte nicht initialisiert werden", e);
        }
    }

    @Override
    public synchronized void upsert(ProgressRecord r) throws IOException {
        String sql = """
            INSERT INTO progress (user_id, item_id, user_name, item_name, position_ticks, paused, observed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(user_id, item_id) DO UPDATE SET
                user_name = excluded.user_name,
                item_name = excluded.item_name,
                position_ticks = excluded.position_ticks,
                paused = excluded.paused,
                observed_at = excluded.observed_at""";
        try (Connection c = DriverManager.getConnection(url);
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, r.userId());
            ps.setString(2, r.itemId());
            ps.setString(3, r.userName());
            ps.setString(4, r.itemName());
            ps.setLong(5, r.positionTicks());
            ps.setInt(6, r.paused() ? 1 : 0);
            ps.setString(7, r.observedAt().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IOException("Speichern fehlgeschlagen", e);
        }
    }

    @Override
    public synchronized List<ProgressRecord> all() throws IOException {
        List<ProgressRecord> result = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url);
             Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(
                 "SELECT * FROM progress ORDER BY user_id, item_id")) {
            while (rs.next()) {
                result.add(new ProgressRecord(
                    rs.getString("user_id"), rs.getString("user_name"),
                    rs.getString("item_id"), rs.getString("item_name"),
                    rs.getLong("position_ticks"), rs.getInt("paused") == 1,
                    Instant.parse(rs.getString("observed_at"))));
            }
        } catch (SQLException e) {
            throw new IOException("Lesen fehlgeschlagen", e);
        }
        return List.copyOf(result);
    }
}