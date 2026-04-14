package com.ebookconverter.report;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.ConversionStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Generates conversion, validation, and accessibility reports in CSV and JSON formats.
 */
public class ConversionReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(ConversionReportGenerator.class);

    private final ObjectMapper mapper;

    public ConversionReportGenerator() {
        mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.findAndRegisterModules();
    }

    /**
     * Generate a JSON metadata report for a parsed book.
     */
    public void generateMetadataJson(Book book, Path outputPath) throws IOException {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("generatedAt", LocalDateTime.now().toString());
        report.put("sourceFile", book.getSourceFile() != null ? book.getSourceFile().toString() : null);
        report.put("sourceFormat", book.getSourceFormat() != null ? book.getSourceFormat().name() : null);
        report.put("title", book.getMetadata().getDisplayTitle());
        report.put("authors", book.getMetadata().getAuthors());
        report.put("publisher", book.getMetadata().getPublisher());
        report.put("language", book.getMetadata().getLanguage());
        report.put("identifier", book.getMetadata().getIdentifier());
        report.put("publicationDate", book.getMetadata().getPublicationDate() != null
                ? book.getMetadata().getPublicationDate().toString() : null);
        report.put("subjects", book.getMetadata().getSubjects());
        report.put("description", book.getMetadata().getDescription());
        report.put("epubVersion", book.getMetadata().getEpubVersion() != null
                ? book.getMetadata().getEpubVersion().name() : null);
        report.put("chapterCount", book.getChapterCount());
        report.put("imageCount", book.getImageCount());
        report.put("wordCount", book.getTotalWordCount());
        report.put("fileSizeBytes", book.getMetadata().getFileSizeBytes());
        report.put("isCorrupt", book.isCorrupt());
        report.put("wasRepaired", book.isWasRepaired());
        report.put("validationIssueCount", book.getValidationIssues().size());

        mapper.writeValue(outputPath.toFile(), report);
        log.info("JSON metadata report written to: {}", outputPath);
    }

    /**
     * Generate a CSV metadata report for a list of books.
     */
    public void generateBatchCsvReport(List<Book> books, Path outputPath) throws IOException {
        StringBuilder csv = new StringBuilder();
        csv.append("Title,Authors,Publisher,Language,Identifier,Format,Chapters,Images,WordCount,IsCorrupt,ValidationIssues\n");

        for (Book book : books) {
            BookMetadata meta = book.getMetadata();
            csv.append(csvEscape(meta.getDisplayTitle())).append(",");
            csv.append(csvEscape(meta.getDisplayAuthors())).append(",");
            csv.append(csvEscape(meta.getPublisher())).append(",");
            csv.append(csvEscape(meta.getLanguage())).append(",");
            csv.append(csvEscape(meta.getIdentifier())).append(",");
            csv.append(csvEscape(book.getSourceFormat() != null ? book.getSourceFormat().name() : "")).append(",");
            csv.append(book.getChapterCount()).append(",");
            csv.append(book.getImageCount()).append(",");
            csv.append(book.getTotalWordCount()).append(",");
            csv.append(book.isCorrupt()).append(",");
            csv.append(book.getValidationIssues().size()).append("\n");
        }

        Files.writeString(outputPath, csv.toString(), StandardCharsets.UTF_8);
        log.info("CSV batch report written to: {}", outputPath);
    }

    /**
     * Generate a validation report for a book.
     */
    public void generateValidationReport(Book book, Path outputPath) throws IOException {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("generatedAt", LocalDateTime.now().toString());
        report.put("file", book.getSourceFile() != null ? book.getSourceFile().toString() : null);
        report.put("title", book.getMetadata().getDisplayTitle());
        report.put("totalIssues", book.getValidationIssues().size());

        Map<String, Long> byLevel = book.getValidationIssues().stream()
                .collect(Collectors.groupingBy(i -> i.getSeverity().name(), Collectors.counting()));
        report.put("issuesByLevel", byLevel);

        List<Map<String, String>> issues = new ArrayList<>();
        for (ValidationIssue issue : book.getValidationIssues()) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("severity", issue.getSeverity().name());
            m.put("category", issue.getCategory().name());
            m.put("code", issue.getCode());
            m.put("message", issue.getMessage());
            m.put("location", issue.getLocation());
            m.put("suggestion", issue.getSuggestion());
            issues.add(m);
        }
        report.put("issues", issues);

        mapper.writeValue(outputPath.toFile(), report);
        log.info("Validation report written to: {}", outputPath);
    }

    /**
     * Generate a job history report for a list of conversion jobs.
     */
    public void generateJobHistoryReport(List<ConversionJob> jobs, Path outputPath) throws IOException {
        StringBuilder csv = new StringBuilder();
        csv.append("JobId,InputFile,OutputFormat,Status,CreatedAt,CompletedAt,OutputSize,Errors,Warnings\n");

        for (ConversionJob job : jobs) {
            csv.append(csvEscape(job.getJobId())).append(",");
            csv.append(csvEscape(job.getInputFile() != null ? job.getInputFile().toString() : "")).append(",");
            csv.append(csvEscape(job.getOutputFormat() != null ? job.getOutputFormat().name() : "")).append(",");
            csv.append(csvEscape(job.getStatus() != null ? job.getStatus().name() : "")).append(",");
            csv.append(csvEscape(job.getCreatedAt() != null ? job.getCreatedAt().toString() : "")).append(",");
            csv.append(csvEscape(job.getCompletedAt() != null ? job.getCompletedAt().toString() : "")).append(",");
            csv.append(job.getOutputFileSizeBytes()).append(",");
            csv.append(job.getErrorMessages().size()).append(",");
            csv.append(job.getWarningMessages().size()).append("\n");
        }

        Files.writeString(outputPath, csv.toString(), StandardCharsets.UTF_8);
        log.info("Job history report written to: {}", outputPath);
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
