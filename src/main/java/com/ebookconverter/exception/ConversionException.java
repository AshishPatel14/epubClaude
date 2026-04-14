package com.ebookconverter.exception;

/**
 * Thrown when a conversion operation fails unrecoverably.
 */
public class ConversionException extends RuntimeException {

    private final String jobId;
    private final String inputFile;

    public ConversionException(String message) {
        super(message);
        this.jobId = null;
        this.inputFile = null;
    }

    public ConversionException(String message, Throwable cause) {
        super(message, cause);
        this.jobId = null;
        this.inputFile = null;
    }

    public ConversionException(String jobId, String inputFile, String message, Throwable cause) {
        super(message, cause);
        this.jobId = jobId;
        this.inputFile = inputFile;
    }

    public String getJobId() { return jobId; }
    public String getInputFile() { return inputFile; }
}
