package com.ebookconverter.model;

import com.ebookconverter.model.enums.InputFormat;

import java.nio.file.Path;
import java.util.*;

/**
 * Central format-independent internal model for any parsed book or document.
 * All parsers produce a Book; all converters consume a Book.
 *
 * <p>This is the "universal intermediate representation" that decouples
 * parsing from conversion, enabling any-to-any format transformation.</p>
 */
public class Book {

    // Source information
    private Path sourceFile;
    private InputFormat sourceFormat;
    private boolean isCorrupt;
    private boolean wasRepaired;
    private boolean requiresOCR;

    // Core content
    private BookMetadata metadata = new BookMetadata();
    private List<Chapter> chapters = new ArrayList<>();
    private List<TOCEntry> tableOfContents = new ArrayList<>();

    // Resources
    private Map<String, BookImage> images = new LinkedHashMap<>();     // id -> image
    private Map<String, String> cssFiles = new LinkedHashMap<>();      // href -> content
    private Map<String, byte[]> fonts = new LinkedHashMap<>();         // href -> bytes
    private Map<String, byte[]> audioFiles = new LinkedHashMap<>();
    private Map<String, byte[]> videoFiles = new LinkedHashMap<>();

    // Raw spine (EPUB) / page order (PDF)
    private List<String> spine = new ArrayList<>();                    // ordered content hrefs

    // Validation & repair
    private List<ValidationIssue> validationIssues = new ArrayList<>();
    private List<String> repairActions = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    // Processing state
    private boolean parsed;
    private boolean validated;
    private long parsingTimeMs;

    public Book() {}

    public Book(Path sourceFile, InputFormat sourceFormat) {
        this.sourceFile = sourceFile;
        this.sourceFormat = sourceFormat;
    }

    // ---- Convenience methods ----

    public void addChapter(Chapter chapter) {
        chapter.setOrder(chapters.size());
        chapters.add(chapter);
    }

    public void addTOCEntry(TOCEntry entry) {
        tableOfContents.add(entry);
    }

    public void addImage(BookImage image) {
        images.put(image.getId() != null ? image.getId() : image.getHref(), image);
    }

    public void addCssFile(String href, String content) {
        cssFiles.put(href, content);
    }

    public void addFont(String href, byte[] data) {
        fonts.put(href, data);
    }

    public void addValidationIssue(ValidationIssue issue) {
        validationIssues.add(issue);
    }

    public void addRepairAction(String action) {
        repairActions.add(action);
    }

    public void addWarning(String warning) {
        warnings.add(warning);
    }

    public Optional<BookImage> getCoverImage() {
        return images.values().stream()
                .filter(BookImage::isCoverImage)
                .findFirst();
    }

    public boolean hasErrors() {
        return validationIssues.stream()
                .anyMatch(i -> i.getSeverity() == ValidationIssue.Severity.ERROR
                        || i.getSeverity() == ValidationIssue.Severity.FATAL);
    }

    public int getChapterCount() { return chapters.size(); }
    public int getImageCount() { return images.size(); }

    public long getTotalWordCount() {
        return chapters.stream()
                .mapToLong(c -> {
                    String text = c.getPlainText();
                    if (text == null || text.isBlank()) return 0;
                    return text.split("\\s+").length;
                }).sum();
    }

    // ---- Getters/Setters ----

    public Path getSourceFile() { return sourceFile; }
    public void setSourceFile(Path sourceFile) { this.sourceFile = sourceFile; }

    public InputFormat getSourceFormat() { return sourceFormat; }
    public void setSourceFormat(InputFormat sourceFormat) { this.sourceFormat = sourceFormat; }

    public boolean isCorrupt() { return isCorrupt; }
    public void setCorrupt(boolean corrupt) { isCorrupt = corrupt; }

    public boolean isWasRepaired() { return wasRepaired; }
    public void setWasRepaired(boolean wasRepaired) { this.wasRepaired = wasRepaired; }

    public boolean isRequiresOCR() { return requiresOCR; }
    public void setRequiresOCR(boolean requiresOCR) { this.requiresOCR = requiresOCR; }

    public BookMetadata getMetadata() { return metadata; }
    public void setMetadata(BookMetadata metadata) { this.metadata = metadata; }

    public List<Chapter> getChapters() { return chapters; }
    public void setChapters(List<Chapter> chapters) { this.chapters = chapters; }

    public List<TOCEntry> getTableOfContents() { return tableOfContents; }
    public void setTableOfContents(List<TOCEntry> tableOfContents) { this.tableOfContents = tableOfContents; }

    public Map<String, BookImage> getImages() { return images; }
    public void setImages(Map<String, BookImage> images) { this.images = images; }

    public Map<String, String> getCssFiles() { return cssFiles; }
    public void setCssFiles(Map<String, String> cssFiles) { this.cssFiles = cssFiles; }

    public Map<String, byte[]> getFonts() { return fonts; }
    public void setFonts(Map<String, byte[]> fonts) { this.fonts = fonts; }

    public Map<String, byte[]> getAudioFiles() { return audioFiles; }
    public void setAudioFiles(Map<String, byte[]> audioFiles) { this.audioFiles = audioFiles; }

    public Map<String, byte[]> getVideoFiles() { return videoFiles; }
    public void setVideoFiles(Map<String, byte[]> videoFiles) { this.videoFiles = videoFiles; }

    public List<String> getSpine() { return spine; }
    public void setSpine(List<String> spine) { this.spine = spine; }

    public List<ValidationIssue> getValidationIssues() { return validationIssues; }
    public void setValidationIssues(List<ValidationIssue> validationIssues) { this.validationIssues = validationIssues; }

    public List<String> getRepairActions() { return repairActions; }
    public void setRepairActions(List<String> repairActions) { this.repairActions = repairActions; }

    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }

    public boolean isParsed() { return parsed; }
    public void setParsed(boolean parsed) { this.parsed = parsed; }

    public boolean isValidated() { return validated; }
    public void setValidated(boolean validated) { this.validated = validated; }

    public long getParsingTimeMs() { return parsingTimeMs; }
    public void setParsingTimeMs(long parsingTimeMs) { this.parsingTimeMs = parsingTimeMs; }

    @Override
    public String toString() {
        return "Book{title='" + metadata.getTitle() + "', format=" + sourceFormat
                + ", chapters=" + chapters.size() + ", images=" + images.size() + "}";
    }
}
