package com.ebookconverter.exception;

/**
 * Thrown when parsing a source document fails.
 */
public class ParserException extends RuntimeException {

    private final String filePath;
    private final boolean isRecoverable;

    public ParserException(String message) {
        super(message);
        this.filePath = null;
        this.isRecoverable = false;
    }

    public ParserException(String message, Throwable cause) {
        super(message, cause);
        this.filePath = null;
        this.isRecoverable = true;
    }

    public ParserException(String filePath, String message, boolean isRecoverable) {
        super(message);
        this.filePath = filePath;
        this.isRecoverable = isRecoverable;
    }

    public ParserException(String filePath, String message, boolean isRecoverable, Throwable cause) {
        super(message, cause);
        this.filePath = filePath;
        this.isRecoverable = isRecoverable;
    }

    public String getFilePath() { return filePath; }
    public boolean isRecoverable() { return isRecoverable; }
}
