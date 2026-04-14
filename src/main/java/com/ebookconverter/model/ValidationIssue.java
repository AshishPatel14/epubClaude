package com.ebookconverter.model;

/**
 * Represents a single validation or accessibility issue found during analysis.
 */
public class ValidationIssue {

    public enum Severity {
        FATAL, ERROR, WARNING, INFO
    }

    public enum Category {
        STRUCTURE, METADATA, MANIFEST, SPINE, TOC, CSS, IMAGE,
        LINK, FONT, ACCESSIBILITY, NCX, OPF, XHTML, ENCODING
    }

    private Severity severity;
    private Category category;
    private String code;        // EPUBCheck error code e.g. "RSC-001"
    private String message;
    private String location;    // file path
    private int lineNumber;
    private int columnNumber;
    private String suggestion;  // how to fix

    public ValidationIssue() {}

    public ValidationIssue(Severity severity, Category category, String code, String message, String location) {
        this.severity = severity;
        this.category = category;
        this.code = code;
        this.message = message;
        this.location = location;
    }

    public static ValidationIssue error(Category category, String code, String message, String location) {
        return new ValidationIssue(Severity.ERROR, category, code, message, location);
    }

    public static ValidationIssue warning(Category category, String code, String message, String location) {
        return new ValidationIssue(Severity.WARNING, category, code, message, location);
    }

    public static ValidationIssue info(Category category, String code, String message, String location) {
        return new ValidationIssue(Severity.INFO, category, code, message, location);
    }

    public static ValidationIssue fatal(Category category, String code, String message, String location) {
        return new ValidationIssue(Severity.FATAL, category, code, message, location);
    }

    // ---- Getters/Setters ----

    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }

    public int getColumnNumber() { return columnNumber; }
    public void setColumnNumber(int columnNumber) { this.columnNumber = columnNumber; }

    public String getSuggestion() { return suggestion; }
    public void setSuggestion(String suggestion) { this.suggestion = suggestion; }

    @Override
    public String toString() {
        return "[" + severity + "] " + code + " @ " + location + ":" + lineNumber + " - " + message;
    }
}
