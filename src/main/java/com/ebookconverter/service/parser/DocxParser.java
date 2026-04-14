package com.ebookconverter.service.parser;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import org.apache.poi.xwpf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Parser for Microsoft Word DOCX files using Apache POI.
 */
public class DocxParser extends AbstractParser {

    private static final Logger log = LoggerFactory.getLogger(DocxParser.class);

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.DOCX);
    }

    @Override
    public boolean canParse(Path filePath) {
        String ext = getExtension(filePath);
        return "docx".equals(ext) && isZipFile(filePath);
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing DOCX: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.DOCX);

        try (InputStream is = Files.newInputStream(filePath);
             XWPFDocument doc = new XWPFDocument(is)) {

            // Metadata from core properties
            org.apache.poi.ooxml.POIXMLProperties.CoreProperties coreProps =
                    doc.getProperties().getCoreProperties();
            BookMetadata meta = book.getMetadata();
            meta.setTitle(safe(coreProps.getTitle()));
            if (coreProps.getCreator() != null) meta.addAuthor(safe(coreProps.getCreator()));
            meta.setDescription(safe(coreProps.getDescription()));
            // language not directly exposed in POI 5.x CoreProperties
            if (coreProps.getKeywords() != null) {
                Arrays.stream(coreProps.getKeywords().split("[,;]"))
                        .map(String::trim).filter(s -> !s.isEmpty())
                        .forEach(meta::addSubject);
            }

            // Build chapters by detecting heading styles
            Chapter currentChapter = null;

            for (XWPFParagraph para : doc.getParagraphs()) {
                String text = para.getText().trim();
                if (text.isEmpty()) continue;

                String styleName = para.getStyle();
                Chapter.ContentBlock.BlockType blockType = styleToBlockType(styleName, para);

                if (isHeadingBlock(blockType)) {
                    if (currentChapter != null) book.addChapter(currentChapter);
                    currentChapter = new Chapter(
                            "chapter-" + (book.getChapterCount() + 1),
                            text,
                            "chapter-" + (book.getChapterCount() + 1)
                    );
                    currentChapter.setPlainText("");
                } else {
                    if (currentChapter == null) {
                        currentChapter = new Chapter("chapter-1",
                                meta.getTitle() != null ? meta.getTitle() : "Content",
                                "chapter-1");
                        currentChapter.setPlainText("");
                    }
                    currentChapter.addContentBlock(new Chapter.ContentBlock(blockType, text));
                    currentChapter.setPlainText(
                            currentChapter.getPlainText() + text + "\n");
                }
            }

            // Process tables
            for (XWPFTable table : doc.getTables()) {
                if (currentChapter == null) {
                    currentChapter = new Chapter("chapter-1", "Content", "chapter-1");
                }
                Chapter.ContentBlock tableBlock =
                        new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.TABLE, "");
                List<List<String>> rows = new ArrayList<>();
                for (XWPFTableRow row : table.getRows()) {
                    List<String> cells = new ArrayList<>();
                    for (XWPFTableCell cell : row.getTableCells()) {
                        cells.add(cell.getText());
                    }
                    rows.add(cells);
                }
                tableBlock.setTableRows(rows);
                currentChapter.addContentBlock(tableBlock);
            }

            if (currentChapter != null) book.addChapter(currentChapter);

            // Extract images
            extractDocxImages(doc, book);

        } catch (IOException e) {
            log.error("Failed to parse DOCX {}: {}", filePath, e.getMessage());
            book.setCorrupt(true);
            book.addWarning("DOCX parse error: " + e.getMessage());
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        return book;
    }

    private Chapter.ContentBlock.BlockType styleToBlockType(String style, XWPFParagraph para) {
        if (style == null) {
            // Check if paragraph is a list
            if (para.getNumID() != null) return Chapter.ContentBlock.BlockType.UNORDERED_LIST;
            return Chapter.ContentBlock.BlockType.PARAGRAPH;
        }
        String s = style.toLowerCase();
        if (s.contains("heading1") || s.equals("h1")) return Chapter.ContentBlock.BlockType.HEADING_1;
        if (s.contains("heading2") || s.equals("h2")) return Chapter.ContentBlock.BlockType.HEADING_2;
        if (s.contains("heading3") || s.equals("h3")) return Chapter.ContentBlock.BlockType.HEADING_3;
        if (s.contains("heading4") || s.equals("h4")) return Chapter.ContentBlock.BlockType.HEADING_4;
        if (s.contains("heading5") || s.equals("h5")) return Chapter.ContentBlock.BlockType.HEADING_5;
        if (s.contains("heading6") || s.equals("h6")) return Chapter.ContentBlock.BlockType.HEADING_6;
        if (s.contains("quote") || s.contains("block")) return Chapter.ContentBlock.BlockType.BLOCKQUOTE;
        if (s.contains("code") || s.contains("pre")) return Chapter.ContentBlock.BlockType.CODE_BLOCK;
        return Chapter.ContentBlock.BlockType.PARAGRAPH;
    }

    private boolean isHeadingBlock(Chapter.ContentBlock.BlockType type) {
        return type == Chapter.ContentBlock.BlockType.HEADING_1
                || type == Chapter.ContentBlock.BlockType.HEADING_2
                || type == Chapter.ContentBlock.BlockType.HEADING_3;
    }

    private void extractDocxImages(XWPFDocument doc, Book book) {
        List<XWPFPictureData> pictures = doc.getAllPictures();
        for (int i = 0; i < pictures.size(); i++) {
            XWPFPictureData pic = pictures.get(i);
            BookImage image = new BookImage(
                    "img-" + i,
                    pic.getFileName(),
                    pic.getPackagePart().getContentType()
            );
            image.setData(pic.getData());
            image.setSizeBytes(pic.getData().length);
            book.addImage(image);
        }
    }
}
