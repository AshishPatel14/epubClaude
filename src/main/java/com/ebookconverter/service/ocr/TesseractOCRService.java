package com.ebookconverter.service.ocr;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.Chapter;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * OCR implementation using Tess4J (Tesseract wrapper).
 */
public class TesseractOCRService implements OCRService {

    private static final Logger log = LoggerFactory.getLogger(TesseractOCRService.class);

    private final Tesseract tesseract;
    private final String tessdataPath;
    private boolean available = false;

    public TesseractOCRService(String tessdataPath) {
        this.tessdataPath = tessdataPath;
        this.tesseract = new Tesseract();
        initTesseract();
    }

    private void initTesseract() {
        try {
            tesseract.setDatapath(tessdataPath.isEmpty() ? "/usr/share/tessdata" : tessdataPath);
            tesseract.setLanguage("eng");
            tesseract.setPageSegMode(1);
            tesseract.setOcrEngineMode(1);
            available = true;
            log.info("Tesseract OCR initialized successfully");
        } catch (Exception e) {
            log.warn("Tesseract initialization failed: {}. OCR will be unavailable.", e.getMessage());
            available = false;
        }
    }

    @Override
    public boolean isAvailable() { return available; }

    @Override
    public String getEngineName() { return "Tesseract OCR"; }

    @Override
    public String extractTextFromImage(BufferedImage image) {
        if (!available) return "";
        try {
            return tesseract.doOCR(image);
        } catch (TesseractException e) {
            log.warn("OCR failed on image: {}", e.getMessage());
            return "";
        }
    }

    @Override
    public void runOCR(Book book) {
        if (!available) {
            book.addWarning("OCR requested but Tesseract is not available. Install Tesseract and configure its path.");
            return;
        }

        Path sourceFile = book.getSourceFile();
        if (sourceFile == null) return;

        log.info("Running OCR on: {}", sourceFile);

        try (PDDocument pdf = Loader.loadPDF(sourceFile.toFile())) {
            PDFRenderer renderer = new PDFRenderer(pdf);
            int pageCount = pdf.getNumberOfPages();

            for (int i = 0; i < pageCount; i++) {
                try {
                    BufferedImage pageImage = renderer.renderImageWithDPI(i, 300);
                    String text = extractTextFromImage(pageImage);

                    if (text != null && !text.isBlank()) {
                        Chapter chapter = new Chapter(
                                "ocr-page-" + (i + 1),
                                "Page " + (i + 1),
                                "ocr-page-" + (i + 1)
                        );
                        chapter.setPlainText(text.trim());
                        chapter.addContentBlock(
                                new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, text.trim()));
                        book.addChapter(chapter);
                    }

                    log.debug("OCR page {}/{} complete", i + 1, pageCount);
                } catch (Exception e) {
                    log.warn("OCR failed on page {}: {}", i + 1, e.getMessage());
                    book.addWarning("OCR failed on page " + (i + 1) + ": " + e.getMessage());
                }
            }

            book.addRepairAction("OCR performed on " + pageCount + " pages using Tesseract");

        } catch (IOException e) {
            log.error("Failed to render PDF for OCR: {}", e.getMessage());
            book.addWarning("OCR failed: " + e.getMessage());
        }
    }
}
