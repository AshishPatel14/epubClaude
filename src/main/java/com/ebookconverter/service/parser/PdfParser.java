package com.ebookconverter.service.parser;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.*;

/**
 * Parser for text-based PDF files.
 * Detects whether the PDF is scanned (image-only) and sets requiresOCR accordingly.
 */
public class PdfParser extends AbstractParser {

    private static final Logger log = LoggerFactory.getLogger(PdfParser.class);
    private static final int MIN_TEXT_CHARS_FOR_TEXT_PDF = 50;

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.PDF, InputFormat.PDF_SCANNED);
    }

    @Override
    public boolean canParse(Path filePath) {
        return isPdfFile(filePath) || "pdf".equals(getExtension(filePath));
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing PDF: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.PDF);

        try (PDDocument pdf = Loader.loadPDF(filePath.toFile())) {
            PDDocumentInformation info = pdf.getDocumentInformation();
            BookMetadata meta = book.getMetadata();
            meta.setPdfVersion(String.valueOf(pdf.getVersion()));
            meta.setPageCount(pdf.getNumberOfPages());
            meta.setEncrypted(pdf.isEncrypted());

            if (info != null) {
                meta.setTitle(safe(info.getTitle()));
                if (info.getAuthor() != null) meta.addAuthor(safe(info.getAuthor()));
                meta.setPublisher(safe(info.getCreator()));
                meta.setCreator(safe(info.getCreator()));
                meta.setProducer(safe(info.getProducer()));
                meta.setDescription(safe(info.getSubject()));
                if (info.getKeywords() != null) {
                    Arrays.stream(info.getKeywords().split("[,;]"))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .forEach(meta::addSubject);
                }
            }

            // Check if PDF has extractable text
            String extractedText = extractTextFromPdf(pdf);
            if (extractedText.length() < MIN_TEXT_CHARS_FOR_TEXT_PDF) {
                log.info("PDF appears to be image-only (scanned): {}", filePath);
                book.setRequiresOCR(true);
                book.setSourceFormat(InputFormat.PDF_SCANNED);
                book.addWarning("PDF contains little or no extractable text. OCR required.");
            } else {
                buildChaptersFromText(extractedText, book, pdf.getNumberOfPages());
            }

        } catch (IOException e) {
            log.error("Failed to parse PDF {}: {}", filePath, e.getMessage());
            book.addWarning("PDF parse error: " + e.getMessage());
            book.setCorrupt(true);
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        return book;
    }

    private String extractTextFromPdf(PDDocument pdf) {
        try {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            StringWriter writer = new StringWriter();
            stripper.writeText(pdf, writer);
            return writer.toString();
        } catch (IOException e) {
            log.warn("Text extraction failed: {}", e.getMessage());
            return "";
        }
    }

    private void buildChaptersFromText(String fullText, Book book, int pageCount) {
        // Split text by form feeds (PDF page boundaries)
        String[] pages = fullText.split("\f");
        Chapter currentChapter = null;

        for (int i = 0; i < pages.length; i++) {
            String pageText = pages[i].trim();
            if (pageText.isEmpty()) continue;

            String[] lines = pageText.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // Heuristic: short lines at start of page may be headings
                if (isLikelyHeading(line, lines)) {
                    if (currentChapter != null) book.addChapter(currentChapter);
                    currentChapter = new Chapter(
                            "page-" + (i + 1),
                            line,
                            "page-" + (i + 1)
                    );
                    currentChapter.setPlainText("");
                } else {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("chapter-1", "Content", "page-1");
                        currentChapter.setPlainText("");
                    }
                    currentChapter.setPlainText(currentChapter.getPlainText() + line + "\n");
                    currentChapter.addContentBlock(
                            new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, line));
                }
            }
        }
        if (currentChapter != null) book.addChapter(currentChapter);

        // If no chapters were split, add a single chapter
        if (book.getChapters().isEmpty()) {
            Chapter single = new Chapter("doc", book.getMetadata().getTitle(), "content");
            single.setPlainText(fullText);
            book.addChapter(single);
        }
    }

    private boolean isLikelyHeading(String line, String[] allLines) {
        // Simple heuristics: short line, capitalized, doesn't end with period
        return line.length() < 80
                && !line.endsWith(".")
                && Character.isUpperCase(line.charAt(0))
                && line.split("\\s+").length <= 10;
    }
}
