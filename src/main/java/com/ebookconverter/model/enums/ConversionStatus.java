package com.ebookconverter.model.enums;

/**
 * Status lifecycle for a conversion job.
 */
public enum ConversionStatus {
    QUEUED("Queued"),
    PARSING("Parsing"),
    VALIDATING("Validating"),
    REPAIRING("Repairing"),
    CONVERTING("Converting"),
    EXPORTING("Exporting"),
    COMPLETED("Completed"),
    COMPLETED_WITH_WARNINGS("Completed with Warnings"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    PAUSED("Paused"),
    SKIPPED("Skipped");

    private final String displayName;

    ConversionStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() { return displayName; }

    public boolean isTerminal() {
        return this == COMPLETED || this == COMPLETED_WITH_WARNINGS
                || this == FAILED || this == CANCELLED || this == SKIPPED;
    }

    public boolean isActive() {
        return this == PARSING || this == VALIDATING || this == REPAIRING
                || this == CONVERTING || this == EXPORTING;
    }
}
