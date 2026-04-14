package com.ebookconverter.service.ocr;

import com.ebookconverter.model.Book;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Strategy interface for OCR engines.
 */
public interface OCRService {

    /**
     * Run OCR on a scanned image or PDF and populate the Book model with extracted text.
     *
     * @param book the book model to populate (already has source file set)
     */
    void runOCR(Book book);

    /**
     * Extract text from a single image.
     */
    String extractTextFromImage(BufferedImage image);

    /**
     * Returns true if the OCR engine is available and configured.
     */
    boolean isAvailable();

    String getEngineName();
}
