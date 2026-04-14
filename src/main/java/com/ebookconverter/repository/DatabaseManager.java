package com.ebookconverter.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;

/**
 * Manages the SQLite database connection and schema initialization.
 * Maintains a single connection per JVM lifecycle (desktop app pattern).
 */
public class DatabaseManager implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);
    private static final String DB_FILENAME = "ebookconverter.db";

    private Connection connection;
    private final Path dbPath;

    public DatabaseManager(Path dataDirectory) {
        this.dbPath = dataDirectory.resolve(DB_FILENAME);
    }

    public void initialize() throws SQLException {
        try {
            Files.createDirectories(dbPath.getParent());
        } catch (IOException e) {
            throw new SQLException("Could not create data directory", e);
        }

        String url = "jdbc:sqlite:" + dbPath.toAbsolutePath().toString().replace("\\", "/");
        connection = DriverManager.getConnection(url);

        // Enable WAL mode for better concurrent performance
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA foreign_keys=ON;");
            stmt.execute("PRAGMA synchronous=NORMAL;");
        }

        createSchema();
        log.info("Database initialized at: {}", dbPath);
    }

    private void createSchema() throws SQLException {
        String schema = """
                CREATE TABLE IF NOT EXISTS conversion_jobs (
                    job_id TEXT PRIMARY KEY,
                    input_file TEXT NOT NULL,
                    output_directory TEXT,
                    input_format TEXT,
                    output_format TEXT,
                    status TEXT NOT NULL DEFAULT 'QUEUED',
                    preset_name TEXT,
                    batch_job_id TEXT,
                    created_at TEXT,
                    started_at TEXT,
                    completed_at TEXT,
                    progress_percent INTEGER DEFAULT 0,
                    current_step TEXT,
                    input_file_size INTEGER DEFAULT 0,
                    output_file_size INTEGER DEFAULT 0,
                    output_file_path TEXT,
                    error_messages TEXT,
                    warning_messages TEXT,
                    retry_count INTEGER DEFAULT 0,
                    should_repair INTEGER DEFAULT 1,
                    should_validate INTEGER DEFAULT 1,
                    should_ocr INTEGER DEFAULT 0
                );

                CREATE INDEX IF NOT EXISTS idx_jobs_status ON conversion_jobs(status);
                CREATE INDEX IF NOT EXISTS idx_jobs_batch ON conversion_jobs(batch_job_id);
                CREATE INDEX IF NOT EXISTS idx_jobs_created ON conversion_jobs(created_at);

                CREATE TABLE IF NOT EXISTS conversion_presets (
                    preset_id TEXT PRIMARY KEY,
                    name TEXT UNIQUE NOT NULL,
                    description TEXT,
                    output_format TEXT,
                    settings_json TEXT,
                    is_default INTEGER DEFAULT 0,
                    created_at TEXT,
                    updated_at TEXT
                );

                CREATE TABLE IF NOT EXISTS app_settings (
                    key TEXT PRIMARY KEY,
                    value TEXT,
                    updated_at TEXT
                );

                CREATE TABLE IF NOT EXISTS audit_log (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TEXT NOT NULL,
                    level TEXT,
                    event_type TEXT,
                    job_id TEXT,
                    message TEXT,
                    details TEXT
                );

                CREATE INDEX IF NOT EXISTS idx_audit_timestamp ON audit_log(timestamp);
                CREATE INDEX IF NOT EXISTS idx_audit_job ON audit_log(job_id);
                """;

        try (Statement stmt = connection.createStatement()) {
            // Execute each statement separately
            for (String sql : schema.split(";")) {
                String trimmed = sql.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }

    public Connection getConnection() {
        return connection;
    }

    public PreparedStatement prepare(String sql) throws SQLException {
        return connection.prepareStatement(sql);
    }

    public void beginTransaction() throws SQLException {
        connection.setAutoCommit(false);
    }

    public void commit() throws SQLException {
        connection.commit();
        connection.setAutoCommit(true);
    }

    public void rollback() {
        try {
            connection.rollback();
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            log.error("Rollback failed: {}", e.getMessage());
        }
    }

    @Override
    public void close() {
        if (connection != null) {
            try {
                connection.close();
                log.info("Database connection closed");
            } catch (SQLException e) {
                log.warn("Error closing database connection: {}", e.getMessage());
            }
        }
    }

    public Path getDbPath() { return dbPath; }
}
