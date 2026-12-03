package com.causaltrace.dao;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.exception.DataAccessException;
import com.causaltrace.model.Finding;
import com.causaltrace.util.JsonUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class FindingDAO {
    private final DatabaseManager dbManager;

    public FindingDAO(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public void replaceInvestigationFindings(String investigationId, List<Finding> findings) {
        String deleteSql = "DELETE FROM investigation_findings WHERE investigation_id = ? AND simulation_run_id IS NULL";
        String insertSql = """
            INSERT INTO investigation_findings (
                id, investigation_id, simulation_run_id, title, target_event_id,
                related_event_ids, evidence_used, reason_for_flagging, confidence_score,
                priority_level, next_step, rule_code, hypothesis_label
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        dbManager.executeInTransaction(conn -> {
            try (PreparedStatement del = conn.prepareStatement(deleteSql)) {
                del.setString(1, investigationId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                for (Finding f : findings) {
                    ins.setString(1, f.getId());
                    ins.setString(2, investigationId);
                    ins.setObject(3, f.getSimulationRunId());
                    ins.setString(4, f.getTitle());
                    ins.setString(5, f.getTargetEventId());
                    ins.setString(6, JsonUtil.toJson(f.getRelatedEventIds()));
                    ins.setString(7, f.getEvidenceUsed());
                    ins.setString(8, f.getReasonForFlagging());
                    ins.setDouble(9, f.getConfidenceScore());
                    ins.setString(10, f.getPriorityLevel());
                    ins.setString(11, f.getNextStep());
                    ins.setString(12, f.getRuleCode());
                    ins.setString(13, f.getHypothesisLabel());
                    ins.addBatch();
                }
                ins.executeBatch();
            }
            return null;
        });
    }

    public List<Finding> findByInvestigation(String investigationId) {
        String sql = "SELECT * FROM investigation_findings WHERE investigation_id = ? AND simulation_run_id IS NULL ORDER BY confidence_score DESC";
        List<Finding> list = new ArrayList<>();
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
            throw new DataAccessException("Failed to fetch findings for " + investigationId, e);
        }
    }

    public int countAllInvestigationFindings() {
        String sql = "SELECT COUNT(*) FROM investigation_findings WHERE simulation_run_id IS NULL";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to count findings", e);
        }
    }

    private Finding mapRow(ResultSet rs) throws SQLException {
        return new Finding(
                rs.getString("id"),
                rs.getString("investigation_id"),
                rs.getString("simulation_run_id"),
                rs.getString("title"),
                rs.getString("target_event_id"),
                JsonUtil.parseStringList(rs.getString("related_event_ids")),
                rs.getString("evidence_used"),
                rs.getString("reason_for_flagging"),
                rs.getDouble("confidence_score"),
                rs.getString("priority_level"),
                rs.getString("next_step"),
                rs.getString("rule_code"),
                rs.getString("hypothesis_label")
        );
    }
}
