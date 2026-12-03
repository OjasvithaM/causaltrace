package com.causaltrace.dao;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.exception.DataAccessException;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class DependencyDAO {
    private final DatabaseManager dbManager;

    public DependencyDAO(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public void save(Dependency dependency) {
        saveAll(List.of(dependency));
    }

    public void saveAll(List<Dependency> dependencies) {
        String sql = """
            INSERT INTO dependencies (id, investigation_id, source_event_id, target_event_id,
                                      dependency_type, confirmed, weight, label, notes)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                source_event_id = excluded.source_event_id,
                target_event_id = excluded.target_event_id,
                dependency_type = excluded.dependency_type,
                confirmed = excluded.confirmed,
                weight = excluded.weight,
                label = excluded.label,
                notes = excluded.notes
            """;
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (Dependency dep : dependencies) {
                    ps.setString(1, dep.getId());
                    ps.setString(2, dep.getInvestigationId());
                    ps.setString(3, dep.getSourceEventId());
                    ps.setString(4, dep.getTargetEventId());
                    ps.setString(5, dep.getDependencyType().name());
                    ps.setInt(6, dep.isConfirmed() ? 1 : 0);
                    ps.setDouble(7, dep.getWeight());
                    ps.setString(8, dep.getLabel());
                    ps.setString(9, dep.getNotes());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    public List<Dependency> findByInvestigation(String investigationId) {
        String sql = "SELECT * FROM dependencies WHERE investigation_id = ?";
        List<Dependency> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, investigationId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to fetch dependencies for " + investigationId, e);
        }
    }

    public void deleteById(String id) {
        String sql = "DELETE FROM dependencies WHERE id = ?";
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public int countAll() {
        String sql = "SELECT COUNT(*) FROM dependencies";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count dependencies", e);
        }
    }

    private Dependency mapRow(ResultSet rs) throws SQLException {
        return new Dependency(
                rs.getString("id"),
                rs.getString("investigation_id"),
                rs.getString("source_event_id"),
                rs.getString("target_event_id"),
                DependencyType.fromString(rs.getString("dependency_type")),
                rs.getInt("confirmed") == 1,
                rs.getDouble("weight"),
                rs.getString("label"),
                rs.getString("notes")
        );
    }
}
