package com.causaltrace.config;

import com.causaltrace.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages SQLite JDBC connections, transaction boundaries, foreign-key enforcement,
 * and automatic relational schema initialization across 7 normalized tables.
 */
public class DatabaseManager {
    private static final Logger LOGGER = AppLogger.getLogger(DatabaseManager.class);
    private final String jdbcUrl;

    public DatabaseManager() {
        this("jdbc:sqlite:causaltrace.db");
    }

    public DatabaseManager(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA journal_mode = WAL;");
        }
        return conn;
    }

    public void initializeDatabase() {
        String[] ddlStatements = new String[]{
            """
            CREATE TABLE IF NOT EXISTS investigations (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                description TEXT NOT NULL,
                category TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'OPEN',
                notes TEXT DEFAULT '',
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS events (
                id TEXT PRIMARY KEY,
                investigation_id TEXT NOT NULL,
                name TEXT NOT NULL,
                event_type TEXT NOT NULL,
                description TEXT NOT NULL,
                timestamp TEXT NOT NULL,
                source_component TEXT NOT NULL,
                severity TEXT NOT NULL,
                process_id TEXT DEFAULT '',
                related_event_ids TEXT DEFAULT '',
                metadata TEXT DEFAULT '{}',
                component_state TEXT DEFAULT 'NOMINAL',
                FOREIGN KEY (investigation_id) REFERENCES investigations(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS dependencies (
                id TEXT PRIMARY KEY,
                investigation_id TEXT NOT NULL,
                source_event_id TEXT NOT NULL,
                target_event_id TEXT NOT NULL,
                dependency_type TEXT NOT NULL,
                confirmed INTEGER NOT NULL DEFAULT 1,
                weight REAL NOT NULL DEFAULT 1.0,
                label TEXT DEFAULT '',
                notes TEXT DEFAULT '',
                FOREIGN KEY (investigation_id) REFERENCES investigations(id) ON DELETE CASCADE,
                FOREIGN KEY (source_event_id) REFERENCES events(id) ON DELETE CASCADE,
                FOREIGN KEY (target_event_id) REFERENCES events(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS investigation_findings (
                id TEXT PRIMARY KEY,
                investigation_id TEXT NOT NULL,
                simulation_run_id TEXT DEFAULT NULL,
                title TEXT NOT NULL,
                target_event_id TEXT DEFAULT '',
                related_event_ids TEXT NOT NULL,
                evidence_used TEXT NOT NULL,
                reason_for_flagging TEXT NOT NULL,
                confidence_score REAL NOT NULL,
                priority_level TEXT NOT NULL,
                next_step TEXT NOT NULL,
                rule_code TEXT NOT NULL,
                hypothesis_label TEXT NOT NULL,
                FOREIGN KEY (investigation_id) REFERENCES investigations(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS simulation_runs (
                id TEXT PRIMARY KEY,
                investigation_id TEXT NOT NULL,
                name TEXT NOT NULL,
                hypothesis_note TEXT DEFAULT '',
                created_at TEXT NOT NULL,
                original_outcome_summary TEXT NOT NULL,
                modified_outcome_summary TEXT NOT NULL,
                findings_snapshot TEXT NOT NULL,
                event_count_before INTEGER NOT NULL,
                event_count_after INTEGER NOT NULL,
                dependency_count_before INTEGER NOT NULL,
                dependency_count_after INTEGER NOT NULL,
                FOREIGN KEY (investigation_id) REFERENCES investigations(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS simulation_changes (
                id TEXT PRIMARY KEY,
                simulation_run_id TEXT NOT NULL,
                change_type TEXT NOT NULL,
                target_id TEXT NOT NULL,
                field_name TEXT NOT NULL,
                old_value TEXT DEFAULT '',
                new_value TEXT DEFAULT '',
                summary TEXT NOT NULL,
                FOREIGN KEY (simulation_run_id) REFERENCES simulation_runs(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS experiment_logs (
                id TEXT PRIMARY KEY,
                simulation_run_id TEXT NOT NULL,
                level TEXT NOT NULL,
                message TEXT NOT NULL,
                logged_at TEXT NOT NULL,
                FOREIGN KEY (simulation_run_id) REFERENCES simulation_runs(id) ON DELETE CASCADE
            );
            """,
            """
            CREATE TABLE IF NOT EXISTS app_metadata (
                meta_key TEXT PRIMARY KEY,
                meta_value TEXT NOT NULL
            );
            """,
            "CREATE INDEX IF NOT EXISTS idx_events_investigation ON events(investigation_id, timestamp);",
            "CREATE INDEX IF NOT EXISTS idx_events_severity ON events(investigation_id, severity);",
            "CREATE INDEX IF NOT EXISTS idx_deps_investigation ON dependencies(investigation_id);",
            "CREATE INDEX IF NOT EXISTS idx_deps_source_target ON dependencies(source_event_id, target_event_id);",
            "CREATE INDEX IF NOT EXISTS idx_findings_investigation ON investigation_findings(investigation_id);",
            "CREATE INDEX IF NOT EXISTS idx_sim_runs_investigation ON simulation_runs(investigation_id, created_at);",
            "CREATE INDEX IF NOT EXISTS idx_sim_changes_run ON simulation_changes(simulation_run_id);",
            "CREATE INDEX IF NOT EXISTS idx_exp_logs_run ON experiment_logs(simulation_run_id);"
        };

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (Statement stmt = conn.createStatement()) {
                for (String sql : ddlStatements) {
                    stmt.execute(sql);
                }
                conn.commit();
                LOGGER.info("SQLite schema initialized successfully for " + jdbcUrl);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Database initialization failed", e);
            throw new DataAccessException("Failed to initialize SQLite database: " + e.getMessage(), e);
        }
    }

    @FunctionalInterface
    public interface SqlTransactionWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    public <T> T executeInTransaction(SqlTransactionWork<T> work) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof DataAccessException dae) {
                    throw dae;
                }
                throw new DataAccessException("Transaction failed and rolled back: " + ex.getMessage(), ex);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to acquire database connection: " + e.getMessage(), e);
        }
    }

    public String getMetadata(String key) {
        String sql = "SELECT meta_value FROM app_metadata WHERE meta_key = ?";
        try (Connection conn = getConnection();
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, key);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("meta_value") : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to read metadata key " + key, e);
        }
    }

    public void setMetadata(String key, String value) {
        String sql = "INSERT INTO app_metadata (meta_key, meta_value) VALUES (?, ?) "
                + "ON CONFLICT(meta_key) DO UPDATE SET meta_value = excluded.meta_value";
        executeInTransaction(conn -> {
            try (java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, key);
                ps.setString(2, value);
                ps.executeUpdate();
            }
            return null;
        });
    }
}
