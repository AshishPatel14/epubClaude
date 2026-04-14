package com.ebookconverter.model.enums;

/**
 * EPUB version identifiers.
 */
public enum EPUBVersion {
    EPUB2("2.0"),
    EPUB3("3.0"),
    EPUB3_1("3.1"),
    EPUB3_2("3.2"),
    FIXED_LAYOUT("Fixed-Layout"),
    UNKNOWN("Unknown");

    private final String versionString;

    EPUBVersion(String versionString) {
        this.versionString = versionString;
    }

    public String getVersionString() { return versionString; }

    public static EPUBVersion fromString(String version) {
        if (version == null) return UNKNOWN;
        return switch (version.trim()) {
            case "2.0", "2" -> EPUB2;
            case "3.0", "3" -> EPUB3;
            case "3.1"      -> EPUB3_1;
            case "3.2"      -> EPUB3_2;
            default         -> UNKNOWN;
        };
    }

    public boolean isEpub3Family() {
        return this == EPUB3 || this == EPUB3_1 || this == EPUB3_2 || this == FIXED_LAYOUT;
    }
}
