package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.Book;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.model.enums.OutputFormat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Converts a Book model to Markdown format.
 */
public class ToMarkdownConverter extends AbstractConverter {

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.MARKDOWN);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to Markdown: {}", outputPath);
        ensureOutputDirectory(outputPath);

        StringBuilder sb = new StringBuilder();

        // YAML front matter
        sb.append("---\n");
        sb.append("title: \"").append(meta(book).getDisplayTitle().replace("\"", "\\\"")).append("\"\n");
        sb.append("author: \"").append(meta(book).getDisplayAuthors().replace("\"", "\\\"")).append("\"\n");
        if (meta(book).getLanguage() != null)
            sb.append("lang: ").append(meta(book).getLanguage()).append("\n");
        if (meta(book).getPublisher() != null)
            sb.append("publisher: \"").append(meta(book).getPublisher()).append("\"\n");
        sb.append("---\n\n");

        // Title
        sb.append("# ").append(meta(book).getDisplayTitle()).append("\n\n");
        sb.append("*").append(meta(book).getDisplayAuthors()).append("*\n\n");
        sb.append("---\n\n");

        // Chapters
        for (Chapter chapter : book.getChapters()) {
            if (chapter.isNavigationDocument()) continue;

            if (chapter.getTitle() != null && !chapter.getTitle().isBlank()) {
                sb.append("## ").append(chapter.getTitle()).append("\n\n");
            }

            for (Chapter.ContentBlock block : chapter.getContentBlocks()) {
                sb.append(blockToMarkdown(block)).append("\n");
            }
            sb.append("\n---\n\n");
        }

        try {
            Files.writeString(outputPath, sb.toString(), StandardCharsets.UTF_8);
            log.info("Markdown written to: {}", outputPath);
        } catch (IOException e) {
            throw new ConversionException("Markdown conversion failed: " + e.getMessage(), e);
        }
    }

    private String blockToMarkdown(Chapter.ContentBlock block) {
        String content = block.getContent() != null ? block.getContent() : "";
        return switch (block.getType()) {
            case HEADING_1 -> "# " + content + "\n";
            case HEADING_2 -> "## " + content + "\n";
            case HEADING_3 -> "### " + content + "\n";
            case HEADING_4 -> "#### " + content + "\n";
            case HEADING_5 -> "##### " + content + "\n";
            case HEADING_6 -> "###### " + content + "\n";
            case PARAGRAPH -> content + "\n";
            case BLOCKQUOTE -> "> " + content.replace("\n", "\n> ") + "\n";
            case CODE_BLOCK -> "```\n" + content + "\n```\n";
            case HORIZONTAL_RULE -> "\n---\n";
            case UNORDERED_LIST -> buildMarkdownList(block.getListItems(), false);
            case ORDERED_LIST   -> buildMarkdownList(block.getListItems(), true);
            case TABLE          -> buildMarkdownTable(block.getTableRows());
            default -> content + "\n";
        };
    }

    private String buildMarkdownList(List<String> items, boolean ordered) {
        if (items == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            sb.append(ordered ? (i + 1) + ". " : "- ")
                    .append(items.get(i)).append("\n");
        }
        return sb.toString();
    }

    private String buildMarkdownTable(List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        boolean firstRow = true;
        for (List<String> row : rows) {
            sb.append("| ").append(String.join(" | ", row)).append(" |\n");
            if (firstRow) {
                sb.append("|");
                row.forEach(c -> sb.append(" --- |"));
                sb.append("\n");
                firstRow = false;
            }
        }
        return sb.toString();
    }
}
