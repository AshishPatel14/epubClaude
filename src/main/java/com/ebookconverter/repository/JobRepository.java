package com.ebookconverter.repository;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.ConversionStatus;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.model.enums.OutputFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data access object for {@link ConversionJob} persistence.
 * Enables resume-after-restart for failed and paused jobs.
 */
public class JobRepository {

    private static final Logger log = LoggerFactory.getLogger(JobRepository.class);

    private final DatabaseManager db;

    private static final String INSERT_SQL = """
            INSERT OR REPLACE INTO conversion_jobs
            (job_id, input_file, output_directory, input_format, output_format, status,
             preset_name, batch_job_id, created_at, started_at, completed_at,
             progress_percent, current_step, input_file_size, output_file_size,
             output_file_path, error_messages, warning_messages, retry_count,
             should_repair, should_validate, should_ocr)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """;

    private static final String SELECT_BY_ID = "SELECT * FROM conversion_jobs WHERE job_id = ?";
    private static final String SELECT_ALL = "SELECT * FROM conversion_jobs ORDER BY created_at DESC";
    private static final String SELECT_BY_STATUS = "SELECT * FROM conversion_jobs WHERE status = ? ORDER BY created_at";
    private static final String UPDATE_STATUS = "UPDATE conversion_jobs SET status = ?, completed_at = ? WHERE job_id = ?";
    private static final String UPDATE_PROGRESS = "UPDATE conversion_jobs SET progress_percent = ?, current_step = ? WHERE job_id = ?";

    public JobRepository(DatabaseManager db) {
        this.db = db;
    }

    public void save(ConversionJob job) {
        try (PreparedStatement stmt = db.prepare(INSERT_SQL)) {
            stmt.setString(1, job.getJobId());
            stmt.setString(2, job.getInputFile() != null ? job.getInputFile().toString() : null);
            stmt.setString(3, job.getOutputDirectory() != null ? job.getOutputDirectory().toString() : null);
            stmt.setString(4, job.getInputFormat() != null ? job.getInputFormat().name() : null);
            stmt.setString(5, job.getOutputFormat() != null ? job.getOutputFormat().name() : null);
            stmt.setString(6, job.getStatus() != null ? job.getStatus().name() : "QUEUED");
            stmt.setString(7, job.getPresetName());
            stmt.setString(8, job.getBatchJobId());
            stmt.setString(9, job.getCreatedAt() != null ? job.getCreatedAt().toString() : null);
            stmt.setString(10, job.getStartedAt() != null ? job.getStartedAt().toString() : null);
            stmt.setString(11, job.getCompletedAt() != null ? job.getCompletedAt().toString() : null);
            stmt.setInt(12, job.getProgressPercent());
            stmt.setString(13, job.getCurrentStep());
            stmt.setLong(14, job.getInputFileSizeBytes());
            stmt.setLong(15, job.getOutputFileSizeBytes());
            stmt.setString(16, job.getOutputFilePath());
            stmt.setString(17, String.join("\n", job.getErrorMessages()));
            stmt.setString(18, String.join("\n", job.getWarningMessages()));
            stmt.setInt(19, job.getRetryCount());
            stmt.setInt(20, job.isShouldRepair() ? 1 : 0);
            stmt.setInt(21, job.isShouldValidate() ? 1 : 0);
            stmt.setInt(22, job.isShouldRunOCR() ? 1 : 0);
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("Failed to save job {}: {}", job.getJobId(), e.getMessage());
        }
    }

    public Optional<ConversionJob> findById(String jobId) {
        try (PreparedStatement stmt = db.prepare(SELECT_BY_ID)) {
            stmt.setString(1, jobId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return Optional.of(mapRow(rs));
        } catch (SQLException e) {
            log.error("Failed to find job {}: {}", jobId, e.getMessage());
        }
        return Optional.empty();
    }

    public List<ConversionJob> findAll() {
        return queryJobs(SELECT_ALL);
    }

    public List<ConversionJob> findByStatus(ConversionStatus status) {
        try (PreparedStatement stmt = db.prepare(SELECT_BY_STATUS)) {
            stmt.setString(1, status.name());
            return mapResultSet(stmt.executeQuery());
        } catch (SQLException e) {
            log.error("Failed to query jobs by status: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Returns jobs that were in progress when the application last exited.
     * These can be retried or re-queued on startup.
     */
    public List<ConversionJob> findIncomplete() {
        String sql = "SELECT * FROM conversion_jobs WHERE status NOT IN ('COMPLETED','COMPLETED_WITH_WARNINGS','CANCELLED','SKIPPED') ORDER BY created_at";
        return queryJobs(sql);
    }

    public void updateStatus(String jobId, ConversionStatus status) {
        try (PreparedStatement stmt = db.prepare(UPDATE_STATUS)) {
            stmt.setString(1, status.name());
            stmt.setString(2, LocalDateTime.now().toString());
            stmt.setString(3, jobId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("Failed to update job status {}: {}", jobId, e.getMessage());
        }
    }

    public void updateProgress(String jobId, int percent, String step) {
        try (PreparedStatement stmt = db.prepare(UPDATE_PROGRESS)) {
            stmt.setInt(1, percent);
            stmt.setString(2, step);
            stmt.setString(3, jobId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.warn("Failed to update job progress {}: {}", jobId, e.getMessage());
        }
    }

    public void deleteJob(String jobId) {
        try (PreparedStatement stmt = db.prepare("DELETE FROM conversion_jobs WHERE job_id = ?")) {
            stmt.setString(1, jobId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("Failed to delete job {}: {}", jobId, e.getMessage());
        }
    }

    public void deleteOlderThan(int daysOld) {
        String sql = "DELETE FROM conversion_jobs WHERE completed_at < datetime('now', '-" + daysOld + " days')";
        try (Statement stmt = db.getConnection().createStatement()) {
            int deleted = stmt.executeUpdate(sql);
            log.info("Deleted {} old job records", deleted);
        } catch (SQLException e) {
            log.error("Failed to purge old jobs: {}", e.getMessage());
        }
    }

    // ---- Helpers ----

    private List<ConversionJob> queryJobs(String sql) {
        try (Statement stmt = db.getConnection().createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return mapResultSet(rs);
        } catch (SQLException e) {
            log.error("Query failed: {}", e.getMessage());
            return List.of();
        }
    }

    private List<ConversionJob> mapResultSet(ResultSet rs) throws SQLException {
        List<ConversionJob> list = new ArrayList<>();
        while (rs.next()) list.add(mapRow(rs));
        return list;
    }

    private ConversionJob mapRow(ResultSet rs) throws SQLException {
        ConversionJob job = new ConversionJob();
        job.setJobId(rs.getString("job_id"));

        String inputFile = rs.getString("input_file");
        if (inputFile != null) job.setInputFile(Path.of(inputFile));

        String outputDir = rs.getString("output_directory");
        if (outputDir != null) job.setOutputDirectory(Path.of(outputDir));

        String inputFormat = rs.getString("input_format");
        if (inputFormat != null) {
            try { job.setInputFormat(InputFormat.valueOf(inputFormat)); } catch (Exception ignored) {}
        }

        String outputFormat = rs.getString("output_format");
        if (outputFormat != null) {
            try { job.setOutputFormat(OutputFormat.valueOf(outputFormat)); } catch (Exception ignored) {}
        }

        String status = rs.getString("status");
        if (status != null) {
            try { job.setStatus(ConversionStatus.valueOf(status)); } catch (Exception ignored) {}
        }

        job.setPresetName(rs.getString("preset_name"));
        job.setBatchJobId(rs.getString("batch_job_id"));

        String createdAt = rs.getString("created_at");
        if (createdAt != null) {
            try { job.setCreatedAt(LocalDateTime.parse(createdAt)); } catch (Exception ignored) {}
        }

        job.setProgressPercent(rs.getInt("progress_percent"));
        job.setCurrentStep(rs.getString("current_step"));
        job.setInputFileSizeBytes(rs.getLong("input_file_size"));
        job.setOutputFileSizeBytes(rs.getLong("output_file_size"));
        job.setOutputFilePath(rs.getString("output_file_path"));

        String errors = rs.getString("error_messages");
        if (errors != null && !errors.isBlank()) {
            for (String e : errors.split("\n")) job.addError(e);
        }

        String warnings = rs.getString("warning_messages");
        if (warnings != null && !warnings.isBlank()) {
            for (String w : warnings.split("\n")) job.addWarning(w);
        }

        job.setRetryCount(rs.getInt("retry_count"));
        job.setShouldRepair(rs.getInt("should_repair") == 1);
        job.setShouldValidate(rs.getInt("should_validate") == 1);
        job.setShouldRunOCR(rs.getInt("should_ocr") == 1);
        return job;
    }
}
