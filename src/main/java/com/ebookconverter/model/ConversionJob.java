package com.ebookconverter.model;

import com.ebookconverter.model.enums.ConversionStatus;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.model.enums.OutputFormat;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a single conversion job in the queue.
 * Persisted to SQLite for resume-after-restart support.
 */
public class ConversionJob {

    private String jobId;
    private Path inputFile;
    private Path outputDirectory;
    private InputFormat inputFormat;
    private OutputFormat outputFormat;
    private ConversionStatus status;
    private String presetName;
    private String batchJobId;        // parent batch ID if part of a batch

    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    private int progressPercent;
    private String currentStep;
    private long inputFileSizeBytes;
    private long outputFileSizeBytes;

    private List<String> errorMessages = new ArrayList<>();
    private List<String> warningMessages = new ArrayList<>();
    private String outputFilePath;

    private int retryCount;
    private int maxRetries = 3;
    private boolean shouldRepair;
    private boolean shouldValidate;
    private boolean shouldRunOCR;

    public ConversionJob() {
        this.jobId = UUID.randomUUID().toString();
        this.status = ConversionStatus.QUEUED;
        this.createdAt = LocalDateTime.now();
    }

    public ConversionJob(Path inputFile, OutputFormat outputFormat, Path outputDirectory) {
        this();
        this.inputFile = inputFile;
        this.outputFormat = outputFormat;
        this.outputDirectory = outputDirectory;
    }

    public void addError(String message) {
        errorMessages.add(message);
    }

    public void addWarning(String message) {
        warningMessages.add(message);
    }

    public boolean canRetry() {
        return retryCount < maxRetries && (status == ConversionStatus.FAILED);
    }

    public void incrementRetry() {
        retryCount++;
        status = ConversionStatus.QUEUED;
    }

    public boolean isComplete() {
        return status != null && status.isTerminal();
    }

    // ---- Getters/Setters ----

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public Path getInputFile() { return inputFile; }
    public void setInputFile(Path inputFile) { this.inputFile = inputFile; }

    public Path getOutputDirectory() { return outputDirectory; }
    public void setOutputDirectory(Path outputDirectory) { this.outputDirectory = outputDirectory; }

    public InputFormat getInputFormat() { return inputFormat; }
    public void setInputFormat(InputFormat inputFormat) { this.inputFormat = inputFormat; }

    public OutputFormat getOutputFormat() { return outputFormat; }
    public void setOutputFormat(OutputFormat outputFormat) { this.outputFormat = outputFormat; }

    public ConversionStatus getStatus() { return status; }
    public void setStatus(ConversionStatus status) { this.status = status; }

    public String getPresetName() { return presetName; }
    public void setPresetName(String presetName) { this.presetName = presetName; }

    public String getBatchJobId() { return batchJobId; }
    public void setBatchJobId(String batchJobId) { this.batchJobId = batchJobId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public int getProgressPercent() { return progressPercent; }
    public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }

    public String getCurrentStep() { return currentStep; }
    public void setCurrentStep(String currentStep) { this.currentStep = currentStep; }

    public long getInputFileSizeBytes() { return inputFileSizeBytes; }
    public void setInputFileSizeBytes(long inputFileSizeBytes) { this.inputFileSizeBytes = inputFileSizeBytes; }

    public long getOutputFileSizeBytes() { return outputFileSizeBytes; }
    public void setOutputFileSizeBytes(long outputFileSizeBytes) { this.outputFileSizeBytes = outputFileSizeBytes; }

    public List<String> getErrorMessages() { return errorMessages; }
    public void setErrorMessages(List<String> errorMessages) { this.errorMessages = errorMessages; }

    public List<String> getWarningMessages() { return warningMessages; }
    public void setWarningMessages(List<String> warningMessages) { this.warningMessages = warningMessages; }

    public String getOutputFilePath() { return outputFilePath; }
    public void setOutputFilePath(String outputFilePath) { this.outputFilePath = outputFilePath; }

    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }

    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }

    public boolean isShouldRepair() { return shouldRepair; }
    public void setShouldRepair(boolean shouldRepair) { this.shouldRepair = shouldRepair; }

    public boolean isShouldValidate() { return shouldValidate; }
    public void setShouldValidate(boolean shouldValidate) { this.shouldValidate = shouldValidate; }

    public boolean isShouldRunOCR() { return shouldRunOCR; }
    public void setShouldRunOCR(boolean shouldRunOCR) { this.shouldRunOCR = shouldRunOCR; }

    @Override
    public String toString() {
        return "ConversionJob{id='" + jobId + "', file='" + inputFile + "', status=" + status + "}";
    }
}
