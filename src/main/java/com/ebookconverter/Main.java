package com.ebookconverter;

import com.ebookconverter.config.AppConfig;
import com.ebookconverter.repository.DatabaseManager;
import com.ebookconverter.repository.JobRepository;
import com.ebookconverter.service.converter.ConverterFactory;
import com.ebookconverter.service.parser.ParserFactory;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import com.ebookconverter.service.validation.EpubValidationService;
import com.ebookconverter.ui.MainFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/**
 * Application entry point.
 *
 * <p>Bootstraps all services, initializes the database, starts the queue,
 * and launches the Swing UI on the Event Dispatch Thread.</p>
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        // Uncaught exception handler for crash reporting
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            log.error("Uncaught exception in thread {}: {}", thread.getName(), throwable.getMessage(), throwable);
            writeCrashReport(throwable);
        });

        log.info("===== Universal eBook Conversion Suite starting =====");

        // Load configuration
        AppConfig config = new AppConfig();
        config.load();
        log.info("Configuration loaded: threads={}, darkMode={}");

        // Initialize database
        DatabaseManager dbManager = new DatabaseManager(config.getDataDirectory());
        try {
            dbManager.initialize();
        } catch (SQLException e) {
            log.error("Database initialization failed: {}", e.getMessage(), e);
            showFatalError("Database initialization failed: " + e.getMessage());
            return;
        }

        JobRepository jobRepository = new JobRepository(dbManager);

        // Build service layer
        EpubRecoveryService recoveryService = new EpubRecoveryService();
        EpubValidationService validationService = new EpubValidationService();
        ParserFactory parserFactory = new ParserFactory(recoveryService);
        ConverterFactory converterFactory = new ConverterFactory();

        // Build and start queue manager
        ConversionQueueManager queueManager = new ConversionQueueManager(
                parserFactory, converterFactory, validationService, config.getThreadCount());

        // Persist job updates to database
        queueManager.setOnJobCompleted(job -> jobRepository.save(job));
        queueManager.setOnJobFailed(job -> jobRepository.save(job));
        queueManager.setOnProgressUpdate(job -> jobRepository.updateProgress(
                job.getJobId(), job.getProgressPercent(), job.getCurrentStep()));

        queueManager.start();

        // Resume incomplete jobs from previous session
        if (config.isResumeOnStartup()) {
            resumeIncompleteJobs(jobRepository, queueManager);
        }

        // Clean up old history
        jobRepository.deleteOlderThan(config.getHistoryRetentionDays());

        // Launch UI
        final ConversionQueueManager qm = queueManager;
        final AppConfig cfg = config;

        SwingUtilities.invokeLater(() -> {
            // Set system properties for better rendering
            System.setProperty("awt.useSystemAAFontSettings", "on");
            System.setProperty("swing.aatext", "true");

            if (System.getProperty("os.name").toLowerCase().contains("mac")) {
                System.setProperty("apple.laf.useScreenMenuBar", "true");
                System.setProperty("com.apple.mrj.application.apple.menu.about.name",
                        "Universal eBook Conversion Suite");
            }

            MainFrame frame = new MainFrame(cfg, qm);
            frame.setVisible(true);
            log.info("UI launched successfully");
        });
    }

    private static void resumeIncompleteJobs(JobRepository repo, ConversionQueueManager queue) {
        var incomplete = repo.findIncomplete();
        if (!incomplete.isEmpty()) {
            log.info("Found {} incomplete jobs from previous session, re-queuing...");
            // Reset stuck CONVERTING/PARSING jobs to QUEUED
            incomplete.forEach(job -> {
                if (job.getStatus() != null && job.getStatus().isActive()) {
                    job.setStatus(com.ebookconverter.model.enums.ConversionStatus.QUEUED);
                    repo.save(job);
                }
            });
            queue.submitBatch(incomplete);
        }
    }

    private static void writeCrashReport(Throwable t) {
        try {
            String home = System.getProperty("user.home");
            java.nio.file.Path crashDir = java.nio.file.Path.of(home, ".ebookconverter", "crashes");
            java.nio.file.Files.createDirectories(crashDir);
            String timestamp = java.time.LocalDateTime.now()
                    .toString().replace(":", "-").replace(".", "-");
            java.nio.file.Path crashFile = crashDir.resolve("crash-" + timestamp + ".txt");
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            java.nio.file.Files.writeString(crashFile, sw.toString());
            log.info("Crash report written to: {}", crashFile);
        } catch (Exception ignored) {}
    }

    private static void showFatalError(String message) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("FATAL: " + message);
        } else {
            JOptionPane.showMessageDialog(null, message,
                    "Fatal Error", JOptionPane.ERROR_MESSAGE);
        }
        System.exit(1);
    }
}
