package com.causaltrace.dao;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.exception.DataAccessException;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Severity;
import com.causaltrace.util.JsonUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EventDAO {
    private final DatabaseManager dbManager;

    public EventDAO(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public void save(Event event) {
        saveAll(List.of(event));
    }

    public void saveAll(List<Event> events) {
        String sql = """
            INSERT INTO events (id, investigation_id, name, event_type, description, timestamp,
                                source_component, severity, process_id, related_event_ids, metadata, component_state)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                name = excluded.name,
                event_type = excluded.event_type,
                description = excluded.description,
                timestamp = excluded.timestamp,
                source_component = excluded.source_component,
                severity = excluded.severity,
                process_id = excluded.process_id,
                related_event_ids = excluded.related_event_ids,
                metadata = excluded.metadata,
                component_state = excluded.component_state
            """;
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (Event event : events) {
                    ps.setString(1, event.getId());
                    ps.setString(2, event.getInvestigationId());
                    ps.setString(3, event.getName());
                    ps.setString(4, event.getEventType().name());
                    ps.setString(5, event.getDescription());
                    ps.setString(6, event.getTimestamp().toString());
                    ps.setString(7, event.getSourceComponent());
                    ps.setString(8, event.getSeverity().name());
                    ps.setString(9, event.getProcessId());
                    ps.setString(10, JsonUtil.toJson(event.getRelatedEventIds()));
                    ps.setString(11, JsonUtil.toJson(event.getMetadata()));
                    ps.setString(12, event.getComponentState());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    public List<Event> findByInvestigation(String investigationId) {
        String sql = "SELECT * FROM events WHERE investigation_id = ? ORDER BY timestamp ASC";
        List<Event> list = new ArrayList<>();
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
            throw new DataAccessException("Failed to fetch events for investigation " + investigationId, e);
        }
    }

    public List<Event> findAll() {
        String sql = "SELECT * FROM events ORDER BY timestamp ASC";
        List<Event> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to load all events", e);
        }
    }

    public Optional<Event> findById(String id) {
        String sql = "SELECT * FROM events WHERE id = ?";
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
            throw new DataAccessException("Failed to load event " + id, e);
        }
    }

    public void deleteById(String id) {
        String sql = "DELETE FROM events WHERE id = ?";
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public int countAll() {
        String sql = "SELECT COUNT(*) FROM events";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count events", e);
        }
    }

    private Event mapRow(ResultSet rs) throws SQLException {
        return new Event(
                rs.getString("id"),
                rs.getString("investigation_id"),
                rs.getString("name"),
                EventType.fromString(rs.getString("event_type")),
                rs.getString("description"),
                Instant.parse(rs.getString("timestamp")),
                rs.getString("source_component"),
                Severity.fromString(rs.getString("severity")),
                rs.getString("process_id"),
                JsonUtil.parseStringList(rs.getString("related_event_ids")),
                JsonUtil.parseStringMap(rs.getString("metadata")),
                rs.getString("component_state")
        );
    }
}
