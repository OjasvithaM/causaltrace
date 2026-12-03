package com.causaltrace.dao;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.exception.DataAccessException;
import com.causaltrace.model.ExperimentLog;
import com.causaltrace.model.SimulationChange;
import com.causaltrace.model.SimulationRun;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SimulationDAO {
    private final DatabaseManager dbManager;

    public SimulationDAO(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public void saveRun(SimulationRun run) {
        String runSql = """
            INSERT INTO simulation_runs (
                id, investigation_id, name, hypothesis_note, created_at,
                original_outcome_summary, modified_outcome_summary, findings_snapshot,
                event_count_before, event_count_after, dependency_count_before, dependency_count_after
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        String changeSql = """
            INSERT INTO simulation_changes (
                id, simulation_run_id, change_type, target_id, field_name, old_value, new_value, summary
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;
        String logSql = """
            INSERT INTO experiment_logs (id, simulation_run_id, level, message, logged_at)
            VALUES (?, ?, ?, ?, ?)
            """;

        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement psRun = conn.prepareStatement(runSql)) {
                psRun.setString(1, run.getId());
                psRun.setString(2, run.getInvestigationId());
                psRun.setString(3, run.getName());
                psRun.setString(4, run.getHypothesisNote());
                psRun.setString(5, run.getCreatedAt().toString());
                psRun.setString(6, run.getOriginalOutcomeSummary());
                psRun.setString(7, run.getModifiedOutcomeSummary());
                psRun.setString(8, run.getFindingsSnapshot());
                psRun.setInt(9, run.getEventCountBefore());
                psRun.setInt(10, run.getEventCountAfter());
                psRun.setInt(11, run.getDependencyCountBefore());
                psRun.setInt(12, run.getDependencyCountAfter());
                psRun.executeUpdate();
            }

            try (PreparedStatement psChange = conn.prepareStatement(changeSql)) {
                for (SimulationChange ch : run.getChanges()) {
                    psChange.setString(1, ch.getId());
                    psChange.setString(2, run.getId());
                    psChange.setString(3, ch.getChangeType());
                    psChange.setString(4, ch.getTargetId());
                    psChange.setString(5, ch.getFieldName());
                    psChange.setString(6, ch.getOldValue());
                    psChange.setString(7, ch.getNewValue());
                    psChange.setString(8, ch.getSummary());
                    psChange.addBatch();
                }
                psChange.executeBatch();
            }

            try (PreparedStatement psLog = conn.prepareStatement(logSql)) {
                for (ExperimentLog log : run.getLogs()) {
                    psLog.setString(1, log.getId());
                    psLog.setString(2, run.getId());
                    psLog.setString(3, log.getLevel());
                    psLog.setString(4, log.getMessage());
                    psLog.setString(5, log.getLoggedAt().toString());
                    psLog.addBatch();
                }
                psLog.executeBatch();
            }
            return null;
        });
    }

    public List<SimulationRun> findByInvestigation(String investigationId) {
        String sql = "SELECT * FROM simulation_runs WHERE investigation_id = ? ORDER BY created_at DESC";
        return queryRuns(sql, investigationId);
    }

    public List<SimulationRun> findAll() {
        String sql = "SELECT * FROM simulation_runs ORDER BY created_at DESC";
        return queryRuns(sql, null);
    }

    public Optional<SimulationRun> findById(String runId) {
        String sql = "SELECT * FROM simulation_runs WHERE id = ?";
        List<SimulationRun> runs = queryRuns(sql, runId);
        return runs.isEmpty() ? Optional.empty() : Optional.of(runs.get(0));
    }

    public void deleteById(String runId) {
        String sql = "DELETE FROM simulation_runs WHERE id = ?";
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, runId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private List<SimulationRun> queryRuns(String sql, String param) {
        List<SimulationRun> runs = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) {
                ps.setString(1, param);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SimulationRun run = new SimulationRun();
                    run.setId(rs.getString("id"));
                    run.setInvestigationId(rs.getString("investigation_id"));
                    run.setName(rs.getString("name"));
                    run.setHypothesisNote(rs.getString("hypothesis_note"));
                    run.setCreatedAt(Instant.parse(rs.getString("created_at")));
                    run.setOriginalOutcomeSummary(rs.getString("original_outcome_summary"));
                    run.setModifiedOutcomeSummary(rs.getString("modified_outcome_summary"));
                    run.setFindingsSnapshot(rs.getString("findings_snapshot"));
                    run.setEventCountBefore(rs.getInt("event_count_before"));
                    run.setEventCountAfter(rs.getInt("event_count_after"));
                    run.setDependencyCountBefore(rs.getInt("dependency_count_before"));
                    run.setDependencyCountAfter(rs.getInt("dependency_count_after"));
                    run.setChanges(findChangesForRun(conn, run.getId()));
                    run.setLogs(findLogsForRun(conn, run.getId()));
                    runs.add(run);
                }
            }
            return runs;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to query simulation runs", e);
        }
    }

    private List<SimulationChange> findChangesForRun(Connection conn, String runId) throws SQLException {
        String sql = "SELECT * FROM simulation_changes WHERE simulation_run_id = ?";
        List<SimulationChange> changes = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    changes.add(new SimulationChange(
                            rs.getString("id"),
                            rs.getString("simulation_run_id"),
                            rs.getString("change_type"),
                            rs.getString("target_id"),
                            rs.getString("field_name"),
                            rs.getString("old_value"),
                            rs.getString("new_value"),
                            rs.getString("summary")
                    ));
                }
            }
        }
        return changes;
    }

    private List<ExperimentLog> findLogsForRun(Connection conn, String runId) throws SQLException {
        String sql = "SELECT * FROM experiment_logs WHERE simulation_run_id = ? ORDER BY logged_at ASC";
        List<ExperimentLog> logs = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(new ExperimentLog(
                            rs.getString("id"),
                            rs.getString("simulation_run_id"),
                            rs.getString("level"),
                            rs.getString("message"),
                            Instant.parse(rs.getString("logged_at"))
                    ));
                }
            }
        }
        return logs;
    }
}
