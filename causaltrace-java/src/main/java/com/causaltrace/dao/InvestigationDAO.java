package com.causaltrace.dao;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.exception.DataAccessException;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.InvestigationStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InvestigationDAO {
    private final DatabaseManager dbManager;

    public InvestigationDAO(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public void save(Investigation investigation) {
        String sql = """
            INSERT INTO investigations (id, title, description, category, status, notes, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                title = excluded.title,
                description = excluded.description,
                category = excluded.category,
                status = excluded.status,
                notes = excluded.notes,
                updated_at = excluded.updated_at
            """;
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, investigation.getId());
                ps.setString(2, investigation.getTitle());
                ps.setString(3, investigation.getDescription());
                ps.setString(4, investigation.getCategory());
                ps.setString(5, investigation.getStatus().name());
                ps.setString(6, investigation.getNotes());
                ps.setString(7, investigation.getCreatedAt().toString());
                ps.setString(8, Instant.now().toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public Optional<Investigation> findById(String id) {
        String sql = "SELECT * FROM investigations WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to find investigation: " + id, e);
        }
    }

    public List<Investigation> findAll() {
        String sql = "SELECT * FROM investigations ORDER BY updated_at DESC";
        List<Investigation> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to list investigations", e);
        }
    }

    public void deleteById(String id) {
        String sql = "DELETE FROM investigations WHERE id = ?";
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public int countAll() {
        String sql = "SELECT COUNT(*) FROM investigations";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count investigations", e);
        }
    }

    public Map<InvestigationStatus, Integer> getStatusDistribution() {
        Map<InvestigationStatus, Integer> counts = new LinkedHashMap<>();
        for (InvestigationStatus st : InvestigationStatus.values()) {
            counts.put(st, 0);
        }
        String sql = "SELECT status, COUNT(*) AS cnt FROM investigations GROUP BY status";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                InvestigationStatus status = InvestigationStatus.fromString(rs.getString("status"));
                counts.put(status, rs.getInt("cnt"));
            }
            return counts;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load status distribution", e);
        }
    }

    private Investigation mapRow(ResultSet rs) throws SQLException {
        return new Investigation(
                rs.getString("id"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getString("category"),
                InvestigationStatus.fromString(rs.getString("status")),
                rs.getString("notes"),
                Instant.parse(rs.getString("created_at")),
                Instant.parse(rs.getString("updated_at"))
        );
    }
}
