package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.Book;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.model.enums.OutputFormat;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Converts a Book model to Microsoft Word DOCX format using Apache POI.
 */
public class ToDocxConverter extends AbstractConverter {

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.DOCX);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to DOCX: {}", outputPath);
        ensureOutputDirectory(outputPath);

        try (XWPFDocument doc = new XWPFDocument()) {

            // Set document properties
            org.apache.poi.ooxml.POIXMLProperties.CoreProperties coreProps =
                    doc.getProperties().getCoreProperties();
            coreProps.setTitle(meta(book).getDisplayTitle());
            coreProps.setCreator(meta(book).getDisplayAuthors());
            if (meta(book).getDescription() != null)
                coreProps.setDescription(meta(book).getDescription());

            // Title paragraph
            XWPFParagraph titlePara = doc.createParagraph();
            titlePara.setStyle("Title");
            XWPFRun titleRun = titlePara.createRun();
            titleRun.setText(meta(book).getDisplayTitle());
            titleRun.setBold(true);
            titleRun.setFontSize(24);

            // Author
            XWPFParagraph authorPara = doc.createParagraph();
            authorPara.setStyle("Subtitle");
            XWPFRun authorRun = authorPara.createRun();
            authorRun.setText(meta(book).getDisplayAuthors());
            authorRun.setFontSize(14);

            // Page break
            XWPFParagraph breakPara = doc.createParagraph();
            breakPara.setPageBreak(true);

            // Chapters
            for (Chapter chapter : book.getChapters()) {
                if (chapter.isNavigationDocument()) continue;

                // Chapter heading
                if (chapter.getTitle() != null && !chapter.getTitle().isBlank()) {
                    XWPFParagraph headingPara = doc.createParagraph();
                    headingPara.setStyle("Heading1");
                    XWPFRun headingRun = headingPara.createRun();
                    headingRun.setText(chapter.getTitle());
                    headingRun.setBold(true);
                    headingRun.setFontSize(16);
                }

                // Content blocks
                for (Chapter.ContentBlock block : chapter.getContentBlocks()) {
                    writeBlock(doc, block);
                }

                // Section break between chapters
                XWPFParagraph sectionBreak = doc.createParagraph();
                sectionBreak.setSpacingAfter(300);
            }

            try (OutputStream os = Files.newOutputStream(outputPath)) {
                doc.write(os);
            }

            log.info("DOCX written to: {}", outputPath);

        } catch (IOException e) {
            throw new ConversionException("DOCX conversion failed: " + e.getMessage(), e);
        }
    }

    private void writeBlock(XWPFDocument doc, Chapter.ContentBlock block) {
        switch (block.getType()) {
            case HEADING_1 -> createHeading(doc, block.getContent(), "Heading1", 16);
            case HEADING_2 -> createHeading(doc, block.getContent(), "Heading2", 14);
            case HEADING_3 -> createHeading(doc, block.getContent(), "Heading3", 13);
            case HEADING_4, HEADING_5, HEADING_6 -> createHeading(doc, block.getContent(), "Heading4", 12);
            case PARAGRAPH -> createParagraph(doc, block.getContent(), false, false);
            case BLOCKQUOTE -> createParagraph(doc, block.getContent(), false, true);
            case CODE_BLOCK -> createCodeBlock(doc, block.getContent());
            case HORIZONTAL_RULE -> createHorizontalRule(doc);
            case UNORDERED_LIST -> createList(doc, block.getListItems(), false);
            case ORDERED_LIST   -> createList(doc, block.getListItems(), true);
            case TABLE          -> createTable(doc, block.getTableRows());
            default -> {
                if (block.getContent() != null && !block.getContent().isBlank())
                    createParagraph(doc, block.getContent(), false, false);
            }
        }
    }

    private void createHeading(XWPFDocument doc, String text, String style, int fontSize) {
        if (text == null || text.isBlank()) return;
        XWPFParagraph para = doc.createParagraph();
        try { para.setStyle(style); } catch (Exception ignored) {}
        XWPFRun run = para.createRun();
        run.setText(text);
        run.setBold(true);
        run.setFontSize(fontSize);
    }

    private void createParagraph(XWPFDocument doc, String text, boolean bold, boolean italic) {
        if (text == null || text.isBlank()) return;
        XWPFParagraph para = doc.createParagraph();
        para.setSpacingAfter(120);
        XWPFRun run = para.createRun();
        run.setText(text);
        run.setBold(bold);
        run.setItalic(italic);
        run.setFontSize(11);
        run.setFontFamily("Times New Roman");
    }

    private void createCodeBlock(XWPFDocument doc, String text) {
        if (text == null || text.isBlank()) return;
        for (String line : text.split("\n")) {
            XWPFParagraph para = doc.createParagraph();
            XWPFRun run = para.createRun();
            run.setText(line);
            run.setFontFamily("Courier New");
            run.setFontSize(9);
        }
    }

    private void createHorizontalRule(XWPFDocument doc) {
        XWPFParagraph para = doc.createParagraph();
        CTP ctp = para.getCTP();
        CTPPr pPr = ctp.addNewPPr();
        CTPBdr borders = pPr.addNewPBdr();
        CTBorder border = borders.addNewBottom();
        border.setVal(STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(6));
        border.setSpace(BigInteger.valueOf(1));
    }

    private void createList(XWPFDocument doc, List<String> items, boolean ordered) {
        if (items == null) return;
        for (int i = 0; i < items.size(); i++) {
            XWPFParagraph para = doc.createParagraph();
            XWPFRun run = para.createRun();
            String prefix = ordered ? (i + 1) + ". " : "\u2022 ";
            run.setText(prefix + items.get(i));
            run.setFontSize(11);
        }
    }

    private void createTable(XWPFDocument doc, List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) return;
        int cols = rows.stream().mapToInt(List::size).max().orElse(1);
        XWPFTable table = doc.createTable(rows.size(), cols);
        table.setWidth("100%");

        for (int r = 0; r < rows.size(); r++) {
            XWPFTableRow row = table.getRow(r);
            List<String> cells = rows.get(r);
            for (int c = 0; c < cells.size(); c++) {
                XWPFTableCell cell = row.getCell(c);
                if (cell == null) cell = row.addNewTableCell();
                XWPFParagraph para = cell.getParagraphArray(0);
                if (para == null) para = cell.addParagraph();
                XWPFRun run = para.createRun();
                run.setText(cells.get(c));
                if (r == 0) run.setBold(true);
            }
        }
    }
}
