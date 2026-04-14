package com.ebookconverter.model.enums;

/**
 * Supported input formats for the Universal eBook Conversion Suite.
 */
public enum InputFormat {
    EPUB2("epub", "EPUB 2"),
    EPUB3("epub", "EPUB 3"),
    EPUB_FIXED("epub", "Fixed-Layout EPUB"),
    EPUB_CORRUPT("epub", "Corrupt EPUB"),
    PDF("pdf", "PDF"),
    PDF_SCANNED("pdf", "Scanned PDF"),
    DOC("doc", "Microsoft Word DOC"),
    DOCX("docx", "Microsoft Word DOCX"),
    TXT("txt", "Plain Text"),
    HTML("html", "HTML"),
    XHTML("xhtml", "XHTML"),
    XML("xml", "XML"),
    MARKDOWN("md", "Markdown"),
    RTF("rtf", "Rich Text Format"),
    ODT("odt", "OpenDocument Text"),
    MOBI("mobi", "Mobipocket MOBI"),
    AZW3("azw3", "Amazon AZW3"),
    FB2("fb2", "FictionBook FB2"),
    CHM("chm", "Compiled HTML Help"),
    CBZ("cbz", "Comic Book ZIP"),
    CBR("cbr", "Comic Book RAR"),
    ZIP("zip", "ZIP Archive"),
    IMAGE_COLLECTION("", "Image Collection"),
    UNKNOWN("", "Unknown");

    private final String extension;
    private final String displayName;

    InputFormat(String extension, String displayName) {
        this.extension = extension;
        this.displayName = displayName;
    }

    public String getExtension() { return extension; }
    public String getDisplayName() { return displayName; }

    public static InputFormat fromExtension(String ext) {
        if (ext == null) return UNKNOWN;
        String lower = ext.toLowerCase().trim().replace(".", "");
        return switch (lower) {
            case "epub" -> EPUB3; // will be refined during parsing
            case "pdf"  -> PDF;
            case "doc"  -> DOC;
            case "docx" -> DOCX;
            case "txt"  -> TXT;
            case "html", "htm" -> HTML;
            case "xhtml" -> XHTML;
            case "xml"  -> XML;
            case "md", "markdown" -> MARKDOWN;
            case "rtf"  -> RTF;
            case "odt"  -> ODT;
            case "mobi" -> MOBI;
            case "azw3", "azw" -> AZW3;
            case "fb2"  -> FB2;
            case "chm"  -> CHM;
            case "cbz"  -> CBZ;
            case "cbr"  -> CBR;
            case "zip"  -> ZIP;
            default     -> UNKNOWN;
        };
    }
}
