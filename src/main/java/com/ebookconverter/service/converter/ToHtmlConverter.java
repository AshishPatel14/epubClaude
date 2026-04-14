package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.Book;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.model.enums.OutputFormat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Converts a Book model to a single HTML file.
 */
public class ToHtmlConverter extends AbstractConverter {

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.HTML, OutputFormat.XHTML);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to HTML: {}", outputPath);
        ensureOutputDirectory(outputPath);

        StringBuilder sb = new StringBuilder();
        String lang = book.getMetadata().getLanguage() != null ? book.getMetadata().getLanguage() : "en";
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html lang=\"").append(lang).append("\">\n<head>\n");
        sb.append("  <meta charset=\"UTF-8\"/>\n");
        sb.append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"/>\n");
        sb.append("  <title>").append(escapeHtml(book.getMetadata().getDisplayTitle())).append("</title>\n");
        sb.append("  <meta name=\"author\" content=\"")
                .append(escapeHtml(book.getMetadata().getDisplayAuthors())).append("\"/>\n");
        sb.append("  <style>\n");
        sb.append(getInlineCss());
        sb.append("  </style>\n</head>\n<body>\n");

        // Book header
        sb.append("<header>\n");
        sb.append("  <h1 class=\"book-title\">")
                .append(escapeHtml(book.getMetadata().getDisplayTitle())).append("</h1>\n");
        sb.append("  <p class=\"book-author\">")
                .append(escapeHtml(book.getMetadata().getDisplayAuthors())).append("</p>\n");
        sb.append("</header>\n\n");

        // TOC
        if (!book.getTableOfContents().isEmpty()) {
            sb.append("<nav id=\"toc\">\n  <h2>Table of Contents</h2>\n  <ol>\n");
            for (int i = 0; i < book.getChapters().size(); i++) {
                Chapter ch = book.getChapters().get(i);
                if (!ch.isNavigationDocument()) {
                    sb.append("    <li><a href=\"#ch-").append(i + 1).append("\">")
                            .append(escapeHtml(ch.getTitle() != null ? ch.getTitle() : "Chapter " + (i + 1)))
                            .append("</a></li>\n");
                }
            }
            sb.append("  </ol>\n</nav>\n\n");
        }

        // Chapters
        for (int i = 0; i < book.getChapters().size(); i++) {
            Chapter chapter = book.getChapters().get(i);
            if (chapter.isNavigationDocument()) continue;
            sb.append("<section id=\"ch-").append(i + 1).append("\" class=\"chapter\">\n");
            if (chapter.getTitle() != null && !chapter.getTitle().isBlank()) {
                sb.append("  <h2>").append(escapeHtml(chapter.getTitle())).append("</h2>\n");
            }
            sb.append(chapterToHtml(chapter));
            sb.append("</section>\n\n");
        }

        sb.append("</body>\n</html>\n");

        try {
            Files.writeString(outputPath, sb.toString(), StandardCharsets.UTF_8);
            log.info("HTML written to: {}", outputPath);
        } catch (IOException e) {
            throw new ConversionException("HTML conversion failed: " + e.getMessage(), e);
        }
    }

    private String getInlineCss() {
        return """
                    body { font-family: Georgia, serif; line-height: 1.6; max-width: 800px; margin: 40px auto; padding: 0 20px; color: #333; }
                    h1 { font-size: 2em; margin-bottom: 0.25em; }
                    h2 { font-size: 1.5em; margin-top: 2em; border-bottom: 1px solid #ccc; }
                    h3 { font-size: 1.25em; margin-top: 1.5em; }
                    p { margin: 0.5em 0; }
                    blockquote { border-left: 4px solid #ccc; margin: 1em 0; padding: 0.5em 1em; font-style: italic; }
                    pre { background: #f8f8f8; padding: 1em; overflow-x: auto; border-radius: 4px; }
                    code { font-family: monospace; font-size: 0.9em; }
                    table { border-collapse: collapse; width: 100%; margin: 1em 0; }
                    th, td { border: 1px solid #ddd; padding: 0.5em 1em; }
                    th { background: #f0f0f0; }
                    nav#toc { background: #f9f9f9; padding: 1em; border-radius: 4px; margin-bottom: 2em; }
                    .book-title { font-size: 2.5em; }
                    .book-author { color: #666; font-size: 1.1em; }
                """;
    }
}
