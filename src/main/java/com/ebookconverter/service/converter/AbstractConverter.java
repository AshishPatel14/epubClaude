package com.ebookconverter.service.converter;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.BookMetadata;
import com.ebookconverter.model.Chapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Base class providing common utility methods for all converters.
 */
public abstract class AbstractConverter implements ConverterStrategy {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    /**
     * Ensure the parent directory for outputPath exists.
     */
    protected void ensureOutputDirectory(Path outputPath) {
        try {
            if (outputPath.getParent() != null) {
                Files.createDirectories(outputPath.getParent());
            }
        } catch (IOException e) {
            log.warn("Could not create output directory {}: {}", outputPath.getParent(), e.getMessage());
        }
    }

    /**
     * Build a full plain text string from the book.
     */
    protected String buildPlainText(Book book) {
        StringBuilder sb = new StringBuilder();
        BookMetadata meta = book.getMetadata();
        sb.append(meta.getDisplayTitle()).append("\n");
        sb.append(meta.getDisplayAuthors()).append("\n");
        sb.append("=".repeat(60)).append("\n\n");

        for (Chapter chapter : book.getChapters()) {
            if (chapter.getTitle() != null && !chapter.getTitle().isBlank()) {
                sb.append(chapter.getTitle()).append("\n");
                sb.append("-".repeat(Math.min(chapter.getTitle().length(), 60))).append("\n\n");
            }
            for (Chapter.ContentBlock block : chapter.getContentBlocks()) {
                appendBlock(sb, block);
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private void appendBlock(StringBuilder sb, Chapter.ContentBlock block) {
        if (block.getContent() != null && !block.getContent().isBlank()) {
            switch (block.getType()) {
                case HEADING_1, HEADING_2, HEADING_3 ->
                        sb.append("\n## ").append(block.getContent()).append("\n\n");
                case PARAGRAPH, BLOCKQUOTE ->
                        sb.append(block.getContent()).append("\n\n");
                case CODE_BLOCK ->
                        sb.append("    ").append(block.getContent()).append("\n\n");
                default -> sb.append(block.getContent()).append("\n");
            }
        }
        if (block.getListItems() != null) {
            for (String item : block.getListItems()) {
                sb.append("  \u2022 ").append(item).append("\n");
            }
            sb.append("\n");
        }
        if (block.getTableRows() != null) {
            for (List<String> row : block.getTableRows()) {
                sb.append(String.join(" | ", row)).append("\n");
            }
            sb.append("\n");
        }
    }

    /**
     * Build HTML body content from a chapter.
     */
    protected String chapterToHtml(Chapter chapter) {
        StringBuilder sb = new StringBuilder();
        for (Chapter.ContentBlock block : chapter.getContentBlocks()) {
            sb.append(blockToHtml(block));
        }
        return sb.toString();
    }

    protected String blockToHtml(Chapter.ContentBlock block) {
        String content = escapeHtml(block.getContent() != null ? block.getContent() : "");
        return switch (block.getType()) {
            case HEADING_1 -> "<h1>" + content + "</h1>\n";
            case HEADING_2 -> "<h2>" + content + "</h2>\n";
            case HEADING_3 -> "<h3>" + content + "</h3>\n";
            case HEADING_4 -> "<h4>" + content + "</h4>\n";
            case HEADING_5 -> "<h5>" + content + "</h5>\n";
            case HEADING_6 -> "<h6>" + content + "</h6>\n";
            case PARAGRAPH -> "<p>" + content + "</p>\n";
            case BLOCKQUOTE -> "<blockquote><p>" + content + "</p></blockquote>\n";
            case CODE_BLOCK -> "<pre><code>" + content + "</code></pre>\n";
            case HORIZONTAL_RULE -> "<hr/>\n";
            case UNORDERED_LIST -> buildHtmlList("ul", block.getListItems());
            case ORDERED_LIST   -> buildHtmlList("ol", block.getListItems());
            case TABLE          -> buildHtmlTable(block.getTableRows());
            default -> "<p>" + content + "</p>\n";
        };
    }

    private String buildHtmlList(String tag, List<String> items) {
        if (items == null || items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<").append(tag).append(">\n");
        for (String item : items) {
            sb.append("  <li>").append(escapeHtml(item)).append("</li>\n");
        }
        sb.append("</").append(tag).append(">\n");
        return sb.toString();
    }

    private String buildHtmlTable(List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("<table>\n");
        boolean firstRow = true;
        for (List<String> row : rows) {
            sb.append("<tr>");
            for (String cell : row) {
                String tag = firstRow ? "th" : "td";
                sb.append("<").append(tag).append(">")
                        .append(escapeHtml(cell))
                        .append("</").append(tag).append(">");
            }
            sb.append("</tr>\n");
            firstRow = false;
        }
        sb.append("</table>\n");
        return sb.toString();
    }

    protected String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    protected BookMetadata meta(Book book) {
        return book.getMetadata();
    }
}
