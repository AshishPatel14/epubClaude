package com.ebookconverter.service.parser;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Parser for plain text files. Attempts charset detection and splits
 * content into chapters by blank-line paragraph groups.
 */
public class TxtParser extends AbstractParser {

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.TXT);
    }

    @Override
    public boolean canParse(Path filePath) {
        return "txt".equals(getExtension(filePath))
                || "text".equals(getExtension(filePath));
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing TXT: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.TXT);

        try {
            String content = readWithCharsetDetection(filePath);
            book.getMetadata().setEncoding("UTF-8");

            String[] lines = content.split("\r?\n");
            Chapter currentChapter = null;
            StringBuilder paragraphBuffer = new StringBuilder();

            for (String line : lines) {
                if (line.isBlank()) {
                    if (paragraphBuffer.length() > 0) {
                        String para = paragraphBuffer.toString().trim();
                        if (currentChapter == null) {
                            currentChapter = new Chapter("ch-1", guessTitle(lines), "ch-1");
                            currentChapter.setPlainText("");
                        }
                        currentChapter.addContentBlock(
                                new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, para));
                        currentChapter.setPlainText(currentChapter.getPlainText() + para + "\n\n");
                        paragraphBuffer.setLength(0);
                    }
                } else if (isChapterHeader(line)) {
                    if (paragraphBuffer.length() > 0) {
                        if (currentChapter == null) currentChapter = new Chapter("ch-0", "Content", "ch-0");
                        currentChapter.addContentBlock(
                                new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH,
                                        paragraphBuffer.toString().trim()));
                        paragraphBuffer.setLength(0);
                    }
                    if (currentChapter != null) book.addChapter(currentChapter);
                    int idx = book.getChapterCount() + 1;
                    currentChapter = new Chapter("ch-" + idx, line.trim(), "ch-" + idx);
                    currentChapter.setPlainText("");
                    currentChapter.addContentBlock(
                            new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_1, line.trim()));
                } else {
                    paragraphBuffer.append(line).append(" ");
                }
            }

            // Flush remaining paragraph
            if (paragraphBuffer.length() > 0) {
                if (currentChapter == null) currentChapter = new Chapter("ch-1", "Content", "ch-1");
                currentChapter.addContentBlock(
                        new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH,
                                paragraphBuffer.toString().trim()));
            }
            if (currentChapter != null) book.addChapter(currentChapter);

            // If no chapters, add a single one
            if (book.getChapters().isEmpty()) {
                Chapter single = new Chapter("content", "Content", "content");
                single.setPlainText(content);
                book.addChapter(single);
            }

        } catch (IOException e) {
            log.error("Failed to parse TXT {}: {}", filePath, e.getMessage());
            book.setCorrupt(true);
            book.addWarning("TXT parse error: " + e.getMessage());
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        return book;
    }

    private String readWithCharsetDetection(Path filePath) throws IOException {
        // Try UTF-8 first, fall back to ISO-8859-1
        try {
            return Files.readString(filePath, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return Files.readString(filePath, Charset.forName("ISO-8859-1"));
        }
    }

    private boolean isChapterHeader(String line) {
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return false;
        // Match "Chapter N", "CHAPTER N", "Part N", Roman numerals, numbered sections
        return trimmed.matches("(?i)(chapter|part|section|book)\\s+[\\dIVXLCDM]+.*")
                || trimmed.matches("[IVX]+\\.?\\s+[A-Z].*")
                || (trimmed.matches("\\d+\\.?\\s+[A-Z].*") && trimmed.length() < 80);
    }

    private String guessTitle(String[] lines) {
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && trimmed.length() < 100) return trimmed;
        }
        return "Untitled";
    }
}
