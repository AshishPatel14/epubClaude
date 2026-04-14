package com.ebookconverter.service.queue;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.ConversionStatus;
import com.ebookconverter.service.converter.ConverterFactory;
import com.ebookconverter.service.converter.ConverterStrategy;
import com.ebookconverter.service.parser.ParserFactory;
import com.ebookconverter.service.parser.ParserStrategy;
import com.ebookconverter.model.Book;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import com.ebookconverter.service.validation.EpubValidationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Central queue manager for all conversion jobs.
 *
 * <p>Manages a thread pool, job lifecycle (QUEUED → CONVERTING → COMPLETED/FAILED),
 * pause/resume/cancel operations, and progress callbacks.</p>
 */
public class ConversionQueueManager {

    private static final Logger log = LoggerFactory.getLogger(ConversionQueueManager.class);

    private final ParserFactory parserFactory;
    private final ConverterFactory converterFactory;
    private final EpubValidationService validationService;

    private final int threadPoolSize;
    private ExecutorService executor;

    // Job registry
    private final Map<String, ConversionJob> jobs = new ConcurrentHashMap<>();
    private final Queue<String> pendingQueue = new ConcurrentLinkedQueue<>();
    private final Map<String, Future<?>> activeFutures = new ConcurrentHashMap<>();

    // State
    private volatile boolean paused = false;
    private volatile boolean running = false;

    // Callbacks
    private Consumer<ConversionJob> onJobStarted;
    private Consumer<ConversionJob> onJobCompleted;
    private Consumer<ConversionJob> onJobFailed;
    private Consumer<ConversionJob> onProgressUpdate;

    public ConversionQueueManager(ParserFactory parserFactory,
                                   ConverterFactory converterFactory,
                                   EpubValidationService validationService,
                                   int threadPoolSize) {
        this.parserFactory = parserFactory;
        this.converterFactory = converterFactory;
        this.validationService = validationService;
        this.threadPoolSize = threadPoolSize;
    }

    // -------------------------------------------------------------------------

    public void start() {
        if (running) return;
        executor = Executors.newFixedThreadPool(threadPoolSize, r -> {
            Thread t = new Thread(r, "converter-worker");
            t.setDaemon(true);
            return t;
        });
        running = true;
        log.info("Queue manager started with {} threads", threadPoolSize);
    }

    public void shutdown() {
        running = false;
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        log.info("Queue manager shut down");
    }

    public String submit(ConversionJob job) {
        jobs.put(job.getJobId(), job);
        pendingQueue.offer(job.getJobId());
        log.info("Job submitted: {} [{}]", job.getJobId(), job.getInputFile().getFileName());
        dispatchNext();
        return job.getJobId();
    }

    public List<String> submitBatch(List<ConversionJob> jobList) {
        List<String> ids = new ArrayList<>();
        for (ConversionJob job : jobList) {
            jobs.put(job.getJobId(), job);
            pendingQueue.offer(job.getJobId());
            ids.add(job.getJobId());
        }
        log.info("Batch of {} jobs submitted", jobList.size());
        dispatchNext();
        return ids;
    }

    public void pause() {
        paused = true;
        log.info("Queue paused");
    }

    public void resume() {
        paused = false;
        log.info("Queue resumed");
        dispatchNext();
    }

    public void cancelJob(String jobId) {
        ConversionJob job = jobs.get(jobId);
        if (job == null) return;

        Future<?> future = activeFutures.get(jobId);
        if (future != null && !future.isDone()) {
            future.cancel(true);
        }

        job.setStatus(ConversionStatus.CANCELLED);
        job.setCompletedAt(LocalDateTime.now());
        pendingQueue.remove(jobId);
        log.info("Job cancelled: {}", jobId);
    }

    public void cancelAll() {
        for (String jobId : activeFutures.keySet()) cancelJob(jobId);
        pendingQueue.clear();
        log.info("All jobs cancelled");
    }

    public void retryJob(String jobId) {
        ConversionJob job = jobs.get(jobId);
        if (job != null && job.canRetry()) {
            job.incrementRetry();
            pendingQueue.offer(jobId);
            log.info("Job requeued for retry: {} (attempt {})", jobId, job.getRetryCount());
            dispatchNext();
        }
    }

    public Optional<ConversionJob> getJob(String jobId) {
        return Optional.ofNullable(jobs.get(jobId));
    }

    public List<ConversionJob> getAllJobs() {
        return new ArrayList<>(jobs.values());
    }

    public List<ConversionJob> getActiveJobs() {
        return jobs.values().stream()
                .filter(j -> j.getStatus().isActive())
                .toList();
    }

    public int getQueueSize() {
        return pendingQueue.size();
    }

    // ---- Callbacks ----

    public void setOnJobStarted(Consumer<ConversionJob> callback) { this.onJobStarted = callback; }
    public void setOnJobCompleted(Consumer<ConversionJob> callback) { this.onJobCompleted = callback; }
    public void setOnJobFailed(Consumer<ConversionJob> callback) { this.onJobFailed = callback; }
    public void setOnProgressUpdate(Consumer<ConversionJob> callback) { this.onProgressUpdate = callback; }

    // -------------------------------------------------------------------------

    private synchronized void dispatchNext() {
        if (!running || paused || executor == null) return;
        while (!pendingQueue.isEmpty()
                && activeFutures.values().stream().filter(f -> !f.isDone()).count() < threadPoolSize) {
            String jobId = pendingQueue.poll();
            if (jobId == null) break;
            ConversionJob job = jobs.get(jobId);
            if (job == null || job.getStatus().isTerminal()) continue;

            Future<?> future = executor.submit(() -> executeJob(job));
            activeFutures.put(jobId, future);
        }
    }

    private void executeJob(ConversionJob job) {
        log.info("Starting job: {} [{}]", job.getJobId(), job.getInputFile().getFileName());
        job.setStatus(ConversionStatus.PARSING);
        job.setStartedAt(LocalDateTime.now());
        updateProgress(job, 0, "Parsing");
        fire(onJobStarted, job);

        try {
            // Step 1: Parse
            ParserStrategy parser = parserFactory.getParser(job.getInputFile())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No parser for: " + job.getInputFile().getFileName()));

            Book book = parser.parse(job.getInputFile());
            updateProgress(job, 30, "Parsing complete");

            // Step 2: Validate
            if (job.isShouldValidate()) {
                job.setStatus(ConversionStatus.VALIDATING);
                updateProgress(job, 40, "Validating");
                validationService.validate(book);
                if (book.hasErrors()) {
                    book.getValidationIssues().stream()
                            .filter(i -> i.getSeverity() == com.ebookconverter.model.ValidationIssue.Severity.ERROR)
                            .forEach(i -> job.addWarning("[VALIDATION] " + i.getMessage()));
                }
            }

            // Step 3: Convert
            job.setStatus(ConversionStatus.CONVERTING);
            updateProgress(job, 60, "Converting");

            ConverterStrategy converter = converterFactory.getConverter(job.getOutputFormat())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "No converter for: " + job.getOutputFormat()));

            String outputFilename = buildOutputFilename(job);
            java.nio.file.Path outputPath = job.getOutputDirectory().resolve(outputFilename);

            converter.convert(book, outputPath);
            job.setOutputFilePath(outputPath.toString());

            try {
                job.setOutputFileSizeBytes(java.nio.file.Files.size(outputPath));
            } catch (Exception ignored) {}

            updateProgress(job, 100, "Complete");

            boolean hasWarnings = !job.getWarningMessages().isEmpty() || book.isWasRepaired();
            job.setStatus(hasWarnings
                    ? ConversionStatus.COMPLETED_WITH_WARNINGS
                    : ConversionStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            log.info("Job completed: {} → {}", job.getJobId(), outputPath);
            fire(onJobCompleted, job);

        } catch (java.util.concurrent.CancellationException e) {
            job.setStatus(ConversionStatus.CANCELLED);
            job.setCompletedAt(LocalDateTime.now());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Job failed: {} — {}", job.getJobId(), e.getMessage(), e);
            job.addError(e.getMessage());
            job.setStatus(ConversionStatus.FAILED);
            job.setCompletedAt(LocalDateTime.now());
            fire(onJobFailed, job);

            if (job.canRetry()) {
                log.info("Scheduling retry for job: {}", job.getJobId());
                job.incrementRetry();
                pendingQueue.offer(job.getJobId());
                dispatchNext();
            }
        } finally {
            activeFutures.remove(job.getJobId());
            dispatchNext();
        }
    }

    private void updateProgress(ConversionJob job, int percent, String step) {
        job.setProgressPercent(percent);
        job.setCurrentStep(step);
        fire(onProgressUpdate, job);
    }

    private void fire(Consumer<ConversionJob> callback, ConversionJob job) {
        if (callback != null) {
            try { callback.accept(job); } catch (Exception e) {
                log.warn("Queue callback error: {}", e.getMessage());
            }
        }
    }

    private String buildOutputFilename(ConversionJob job) {
        String inputName = job.getInputFile().getFileName().toString();
        int dot = inputName.lastIndexOf('.');
        String baseName = dot > 0 ? inputName.substring(0, dot) : inputName;
        String ext = job.getOutputFormat().getExtension();
        return baseName + (ext.isEmpty() ? "" : "." + ext);
    }
}
