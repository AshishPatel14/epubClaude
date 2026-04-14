package com.ebookconverter.model.enums;

/**
 * Supported output formats for the Universal eBook Conversion Suite.
 */
public enum OutputFormat {
    PDF("pdf", "PDF"),
    PDF_SEARCHABLE("pdf", "Searchable PDF"),
    DOCX("docx", "Microsoft Word DOCX"),
    DOC("doc", "Microsoft Word DOC"),
    TXT("txt", "Plain Text"),
    HTML("html", "HTML"),
    XHTML("xhtml", "XHTML"),
    XML("xml", "XML"),
    MARKDOWN("md", "Markdown"),
    RTF("rtf", "Rich Text Format"),
    ODT("odt", "OpenDocument Text"),
    EPUB2("epub", "EPUB 2"),
    EPUB3("epub", "EPUB 3"),
    EPUB_ACCESSIBLE("epub", "Accessible EPUB"),
    MOBI("mobi", "MOBI"),
    AZW3("azw3", "AZW3"),
    FB2("fb2", "FictionBook 2"),
    JPEG("jpg", "JPEG Images"),
    PNG("png", "PNG Images"),
    TIFF("tiff", "TIFF Images"),
    BMP("bmp", "BMP Images"),
    SVG("svg", "SVG"),
    GIF("gif", "GIF Images"),
    CSV_METADATA("csv", "CSV Metadata Report"),
    JSON_METADATA("json", "JSON Metadata Report"),
    EXTRACTED_IMAGES("", "Extracted Images Folder"),
    EXTRACTED_CSS("", "Extracted CSS Folder"),
    PLAIN_TEXT_ARCHIVE("zip", "Plain Text Archive");

    private final String extension;
    private final String displayName;

    OutputFormat(String extension, String displayName) {
        this.extension = extension;
        this.displayName = displayName;
    }

    public String getExtension() { return extension; }
    public String getDisplayName() { return displayName; }

    public boolean isImageFormat() {
        return this == JPEG || this == PNG || this == TIFF || this == BMP || this == GIF || this == SVG;
    }

    public boolean isDocumentFormat() {
        return !isImageFormat() && !isReportFormat() && !isExtractionFormat();
    }

    public boolean isReportFormat() {
        return this == CSV_METADATA || this == JSON_METADATA;
    }

    public boolean isExtractionFormat() {
        return this == EXTRACTED_IMAGES || this == EXTRACTED_CSS || this == PLAIN_TEXT_ARCHIVE;
    }
}
