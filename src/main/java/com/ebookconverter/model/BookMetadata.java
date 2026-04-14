package com.ebookconverter.model;

import com.ebookconverter.model.enums.EPUBVersion;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Format-independent metadata model for any book/document.
 * Covers Dublin Core, EPUB OPF, PDF XMP, and custom fields.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class BookMetadata {

    // Dublin Core Core
    private String title;
    private String subtitle;
    private List<String> authors = new ArrayList<>();
    private List<String> contributors = new ArrayList<>();
    private String publisher;
    private String description;
    private String language;
    private String identifier;          // ISBN, DOI, UUID
    private String identifierType;      // isbn13, isbn10, doi, uuid
    private LocalDate publicationDate;
    private LocalDate modifiedDate;
    private List<String> subjects = new ArrayList<>();
    private List<String> rights = new ArrayList<>();
    private String source;
    private String relation;
    private String coverage;
    private String type;
    private String format;

    // EPUB-specific
    private EPUBVersion epubVersion;
    private String uniqueIdentifier;
    private String opfPath;
    private String ncxPath;
    private String navDocPath;
    private String coverImagePath;
    private boolean isFixedLayout;
    private boolean isAccessible;
    private String accessibilityConformance;
    private List<String> accessModes = new ArrayList<>();
    private List<String> accessibilityFeatures = new ArrayList<>();
    private List<String> accessibilityHazards = new ArrayList<>();

    // PDF-specific
    private String pdfVersion;
    private boolean isTaggedPdf;
    private boolean isEncrypted;
    private int pageCount;
    private String creator;
    private String producer;

    // Technical
    private long fileSizeBytes;
    private String mimeType;
    private String encoding;
    private String checksum;

    // Custom / vendor-specific
    private Map<String, String> customFields = new HashMap<>();

    // Constructors
    public BookMetadata() {}

    public BookMetadata(String title) {
        this.title = title;
    }

    // ---- Getters and Setters ----

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public List<String> getAuthors() { return authors; }
    public void setAuthors(List<String> authors) { this.authors = authors; }
    public void addAuthor(String author) { if (author != null && !author.isBlank()) this.authors.add(author); }

    public List<String> getContributors() { return contributors; }
    public void setContributors(List<String> contributors) { this.contributors = contributors; }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getIdentifier() { return identifier; }
    public void setIdentifier(String identifier) { this.identifier = identifier; }

    public String getIdentifierType() { return identifierType; }
    public void setIdentifierType(String identifierType) { this.identifierType = identifierType; }

    public LocalDate getPublicationDate() { return publicationDate; }
    public void setPublicationDate(LocalDate publicationDate) { this.publicationDate = publicationDate; }

    public LocalDate getModifiedDate() { return modifiedDate; }
    public void setModifiedDate(LocalDate modifiedDate) { this.modifiedDate = modifiedDate; }

    public List<String> getSubjects() { return subjects; }
    public void setSubjects(List<String> subjects) { this.subjects = subjects; }
    public void addSubject(String subject) { if (subject != null) this.subjects.add(subject); }

    public List<String> getRights() { return rights; }
    public void setRights(List<String> rights) { this.rights = rights; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getRelation() { return relation; }
    public void setRelation(String relation) { this.relation = relation; }

    public String getCoverage() { return coverage; }
    public void setCoverage(String coverage) { this.coverage = coverage; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }

    public EPUBVersion getEpubVersion() { return epubVersion; }
    public void setEpubVersion(EPUBVersion epubVersion) { this.epubVersion = epubVersion; }

    public String getUniqueIdentifier() { return uniqueIdentifier; }
    public void setUniqueIdentifier(String uniqueIdentifier) { this.uniqueIdentifier = uniqueIdentifier; }

    public String getOpfPath() { return opfPath; }
    public void setOpfPath(String opfPath) { this.opfPath = opfPath; }

    public String getNcxPath() { return ncxPath; }
    public void setNcxPath(String ncxPath) { this.ncxPath = ncxPath; }

    public String getNavDocPath() { return navDocPath; }
    public void setNavDocPath(String navDocPath) { this.navDocPath = navDocPath; }

    public String getCoverImagePath() { return coverImagePath; }
    public void setCoverImagePath(String coverImagePath) { this.coverImagePath = coverImagePath; }

    public boolean isFixedLayout() { return isFixedLayout; }
    public void setFixedLayout(boolean fixedLayout) { isFixedLayout = fixedLayout; }

    public boolean isAccessible() { return isAccessible; }
    public void setAccessible(boolean accessible) { isAccessible = accessible; }

    public String getAccessibilityConformance() { return accessibilityConformance; }
    public void setAccessibilityConformance(String accessibilityConformance) { this.accessibilityConformance = accessibilityConformance; }

    public List<String> getAccessModes() { return accessModes; }
    public void setAccessModes(List<String> accessModes) { this.accessModes = accessModes; }

    public List<String> getAccessibilityFeatures() { return accessibilityFeatures; }
    public void setAccessibilityFeatures(List<String> accessibilityFeatures) { this.accessibilityFeatures = accessibilityFeatures; }

    public List<String> getAccessibilityHazards() { return accessibilityHazards; }
    public void setAccessibilityHazards(List<String> accessibilityHazards) { this.accessibilityHazards = accessibilityHazards; }

    public String getPdfVersion() { return pdfVersion; }
    public void setPdfVersion(String pdfVersion) { this.pdfVersion = pdfVersion; }

    public boolean isTaggedPdf() { return isTaggedPdf; }
    public void setTaggedPdf(boolean taggedPdf) { isTaggedPdf = taggedPdf; }

    public boolean isEncrypted() { return isEncrypted; }
    public void setEncrypted(boolean encrypted) { isEncrypted = encrypted; }

    public int getPageCount() { return pageCount; }
    public void setPageCount(int pageCount) { this.pageCount = pageCount; }

    public String getCreator() { return creator; }
    public void setCreator(String creator) { this.creator = creator; }

    public String getProducer() { return producer; }
    public void setProducer(String producer) { this.producer = producer; }

    public long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getEncoding() { return encoding; }
    public void setEncoding(String encoding) { this.encoding = encoding; }

    public String getChecksum() { return checksum; }
    public void setChecksum(String checksum) { this.checksum = checksum; }

    public Map<String, String> getCustomFields() { return customFields; }
    public void setCustomFields(Map<String, String> customFields) { this.customFields = customFields; }
    public void addCustomField(String key, String value) { this.customFields.put(key, value); }

    public String getDisplayTitle() {
        if (title == null || title.isBlank()) return "Untitled";
        if (subtitle != null && !subtitle.isBlank()) return title + ": " + subtitle;
        return title;
    }

    public String getDisplayAuthors() {
        if (authors.isEmpty()) return "Unknown Author";
        return String.join("; ", authors);
    }

    @Override
    public String toString() {
        return "BookMetadata{title='" + title + "', authors=" + authors + ", epubVersion=" + epubVersion + "}";
    }
}
