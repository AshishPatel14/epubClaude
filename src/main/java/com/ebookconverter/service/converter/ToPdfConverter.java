package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.Book;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.model.enums.OutputFormat;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;

import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/**
 * Converts a normalized Book model to PDF with full Unicode support.
 *
 * Font strategy (first existing path wins):
 *   Regular  → Arial / Segoe UI / LiberationSans / DejaVuSans
 *   Bold     → Arial Bold / Segoe UI Bold / LiberationSans-Bold / DejaVuSans-Bold
 *   Mono     → Courier New / Consolas / LiberationMono / DejaVuSansMono
 *
 * All fonts are loaded via PDType0Font (composite TrueType), which supports
 * the full Unicode range.  The old PDType1Font / WinAnsi path is kept only
 * as a last-resort fallback.
 */
public class ToPdfConverter extends AbstractConverter {

    // ── Font candidates (ordered by preference) ───────────────────────────────

    private static final String[] REGULAR_FONTS = {
        "C:/Windows/Fonts/arial.ttf",
        "C:/Windows/Fonts/segoeui.ttf",
        "C:/Windows/Fonts/calibri.ttf",
        "/Library/Fonts/Arial.ttf",
        "/System/Library/Fonts/Supplemental/Arial.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"
    };
    private static final String[] BOLD_FONTS = {
        "C:/Windows/Fonts/arialbd.ttf",
        "C:/Windows/Fonts/segoeuib.ttf",
        "C:/Windows/Fonts/calibrib.ttf",
        "/Library/Fonts/Arial Bold.ttf",
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
    };
    private static final String[] MONO_FONTS = {
        "C:/Windows/Fonts/cour.ttf",
        "C:/Windows/Fonts/consola.ttf",
        "C:/Windows/Fonts/lucon.ttf",
        "/Library/Fonts/Courier New.ttf",
        "/System/Library/Fonts/Supplemental/Courier New.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationMono-Regular.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf",
        "/usr/share/fonts/truetype/noto/NotoMono-Regular.ttf"
    };

    // ── Converter interface ───────────────────────────────────────────────────

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.PDF, OutputFormat.PDF_SEARCHABLE);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to PDF: {}", outputPath);
        ensureOutputDirectory(outputPath);

        try (PDDocument pdf = new PDDocument()) {

            PDFont fontReg  = loadUnicodeFont(pdf, REGULAR_FONTS, Standard14Fonts.FontName.HELVETICA);
            PDFont fontBold = loadUnicodeFont(pdf, BOLD_FONTS,    Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont fontMono = loadUnicodeFont(pdf, MONO_FONTS,    Standard14Fonts.FontName.COURIER);

            log.info("PDF fonts: regular={}, bold={}, mono={}",
                fontReg.getName(), fontBold.getName(), fontMono.getName());

            // Metadata
            PDDocumentInformation info = pdf.getDocumentInformation();
            info.setTitle(meta(book).getDisplayTitle());
            info.setAuthor(meta(book).getDisplayAuthors());
            if (meta(book).getPublisher() != null) info.setCreator(meta(book).getPublisher());
            info.setProducer("Universal eBook Conversion Suite");

            PdfWriter w = new PdfWriter(pdf, fontReg, fontBold, fontMono);

            // Title page
            w.newPage();
            w.writeTitlePage(
                meta(book).getDisplayTitle(),
                meta(book).getDisplayAuthors(),
                meta(book).getPublisher()
            );

            // Chapters
            for (Chapter ch : book.getChapters()) {
                if (ch.isNavigationDocument()) continue;
                w.newPage();
                if (ch.getTitle() != null && !ch.getTitle().isBlank())
                    w.writeH1(ch.getTitle());
                for (Chapter.ContentBlock blk : ch.getContentBlocks())
                    writeBlock(w, blk);
            }

            w.close();
            pdf.save(outputPath.toFile());
            log.info("PDF saved: {}", outputPath);

        } catch (IOException e) {
            throw new ConversionException("PDF conversion failed: " + e.getMessage(), e);
        }
    }

    // ── Font loader ───────────────────────────────────────────────────────────

    private PDFont loadUnicodeFont(PDDocument doc, String[] candidates,
                                   Standard14Fonts.FontName fallback) {
        for (String path : candidates) {
            File f = new File(path);
            if (f.exists()) {
                try (FileInputStream fis = new FileInputStream(f)) {
                    return PDType0Font.load(doc, fis, true);  // embedded = true
                } catch (IOException ex) {
                    log.debug("Font load skipped {}: {}", path, ex.getMessage());
                }
            }
        }
        log.warn("No TrueType font found — falling back to {} (ASCII/WinAnsi only)", fallback);
        return new PDType1Font(fallback);
    }

    // ── Content-block dispatcher ──────────────────────────────────────────────

    private void writeBlock(PdfWriter w, Chapter.ContentBlock b) throws IOException {
        switch (b.getType()) {
            case HEADING_1                    -> w.writeH1(b.getContent());
            case HEADING_2                    -> w.writeH2(b.getContent());
            case HEADING_3                    -> w.writeH3(b.getContent());
            case HEADING_4, HEADING_5, HEADING_6 -> w.writeH4(b.getContent());
            case PARAGRAPH                    -> w.writeParagraph(b.getContent());
            case BLOCKQUOTE                   -> w.writeBlockquote(b.getContent());
            case CODE_BLOCK                   -> w.writeCode(b.getContent());
            case HORIZONTAL_RULE              -> w.writeRule();
            case FOOTNOTE, ASIDE              -> w.writeAside(b.getContent());
            case UNORDERED_LIST -> {
                if (b.getListItems() != null) w.writeBulletList(b.getListItems());
            }
            case ORDERED_LIST -> {
                if (b.getListItems() != null) w.writeNumberedList(b.getListItems());
            }
            case TABLE -> {
                if (b.getTableRows() != null) w.writeTable(b.getTableRows());
            }
            default -> {
                if (b.getContent() != null) w.writeParagraph(b.getContent());
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  PdfWriter — low-level page renderer
    // ─────────────────────────────────────────────────────────────────────────

    private static final class PdfWriter {

        // Page geometry
        private static final float PW        = PDRectangle.A4.getWidth();
        private static final float PH        = PDRectangle.A4.getHeight();
        private static final float ML        = 72f;   // left margin
        private static final float MR        = 72f;   // right margin
        private static final float MT        = 80f;   // top margin
        private static final float MB        = 60f;   // bottom margin
        private static final float TW        = PW - ML - MR;  // text width

        // Font sizes
        private static final float SZ_TITLE  = 26f;
        private static final float SZ_H1     = 20f;
        private static final float SZ_H2     = 16f;
        private static final float SZ_H3     = 13f;
        private static final float SZ_H4     = 12f;
        private static final float SZ_BODY   = 11f;
        private static final float SZ_SMALL  = 9f;
        private static final float LH        = 1.55f;  // line-height multiplier

        // Colours
        private static final Color BLACK     = Color.BLACK;
        private static final Color C_ACCENT  = new Color(45, 105, 235);
        private static final Color C_H2_LINE = new Color(180, 190, 210);
        private static final Color C_BQ_BAR  = new Color(100, 149, 237);
        private static final Color C_CODE_BG = new Color(240, 242, 245);
        private static final Color C_TBL_HDR = new Color(225, 230, 240);
        private static final Color C_TBL_BDR = new Color(180, 190, 205);
        private static final Color C_MUTED   = new Color(110, 110, 120);
        private static final Color C_PG_NUM  = new Color(150, 155, 165);

        private final PDDocument            doc;
        private final PDFont                fReg, fBold, fMono;
        private       PDPage                page;
        private       PDPageContentStream   cs;
        private       float                 y;
        private       int                   pageNum = 0;

        PdfWriter(PDDocument doc, PDFont fReg, PDFont fBold, PDFont fMono) {
            this.doc   = doc;
            this.fReg  = fReg;
            this.fBold = fBold;
            this.fMono = fMono;
        }

        // ── Page management ───────────────────────────────────────────────────

        void newPage() throws IOException {
            closeStream();
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            cs  = new PDPageContentStream(doc, page);
            y   = PH - MT;
            pageNum++;
            if (pageNum > 1) drawPageFooter();
        }

        private void drawPageFooter() throws IOException {
            String num = String.valueOf(pageNum - 1);  // title page is unnumbered
            try {
                float tw = fReg.getStringWidth(num) / 1000f * SZ_SMALL;
                cs.setNonStrokingColor(C_PG_NUM);
                cs.beginText();
                cs.setFont(fReg, SZ_SMALL);
                cs.newLineAtOffset((PW - tw) / 2f, MB / 2f);
                cs.showText(num);
                cs.endText();
                cs.setNonStrokingColor(BLACK);
            } catch (Exception ignored) {}
        }

        // ── Title page ────────────────────────────────────────────────────────

        void writeTitlePage(String title, String author, String publisher) throws IOException {
            float cy = PH * 0.58f;

            // Top accent bar
            fillRect(ML, cy + 50, TW, 3, C_ACCENT);

            // Title
            textCentered(clean(title), fBold, SZ_TITLE, cy, BLACK);
            cy -= SZ_TITLE * LH + 8;

            // Author
            if (notBlank(author)) {
                textCentered(clean(author), fReg, 14f, cy, C_MUTED);
                cy -= 14f * LH + 4;
            }

            // Publisher
            if (notBlank(publisher)) {
                textCentered(clean(publisher), fReg, 10f, cy, C_MUTED);
            }

            // Bottom rule
            fillRect(ML, MB + 24, TW, 1, C_H2_LINE);
        }

        // ── Headings ──────────────────────────────────────────────────────────

        void writeH1(String text) throws IOException {
            if (!notBlank(text)) return;
            gap(14);
            need(SZ_H1 * LH + 6);
            // Blue left accent bar
            fillRect(ML, y - SZ_H1 * 0.2f, 4, SZ_H1 * 1.15f, C_ACCENT);
            flowLines(clean(text), fBold, SZ_H1, ML + 12, TW - 12, BLACK);
            gap(8);
        }

        void writeH2(String text) throws IOException {
            if (!notBlank(text)) return;
            gap(10);
            need(SZ_H2 * LH + 6);
            flowLines(clean(text), fBold, SZ_H2, ML, TW, BLACK);
            // Underline
            strokeLine(ML, y + 3, ML + TW, y + 3, 0.5f, C_H2_LINE);
            gap(6);
        }

        void writeH3(String text) throws IOException {
            if (!notBlank(text)) return;
            gap(8);
            need(SZ_H3 * LH);
            flowLines(clean(text), fBold, SZ_H3, ML, TW, BLACK);
            gap(4);
        }

        void writeH4(String text) throws IOException {
            if (!notBlank(text)) return;
            gap(6);
            need(SZ_H4 * LH);
            flowLines(clean(text), fBold, SZ_H4, ML, TW, BLACK);
            gap(2);
        }

        // ── Body text ─────────────────────────────────────────────────────────

        void writeParagraph(String text) throws IOException {
            if (!notBlank(text)) return;
            flowLines(clean(text), fReg, SZ_BODY, ML, TW, BLACK);
            gap(5);
        }

        void writeBlockquote(String text) throws IOException {
            if (!notBlank(text)) return;
            float indent = 22f;
            float bqW    = TW - indent - 6f;
            List<String> lines = wrap(clean(text), fReg, SZ_BODY, bqW);
            // Left bar
            float barH = lines.size() * SZ_BODY * LH + 2;
            fillRect(ML + 6, y - barH + SZ_BODY * 0.3f, 3, barH, C_BQ_BAR);
            // Text in muted colour
            for (String line : lines) {
                need(SZ_BODY * LH);
                textAt(line, fReg, SZ_BODY, ML + indent, y, C_MUTED);
                y -= SZ_BODY * LH;
            }
            gap(6);
        }

        void writeCode(String text) throws IOException {
            if (!notBlank(text)) return;
            String[] codeLines = text.split("\n", -1);
            float bh = codeLines.length * SZ_SMALL * LH + 14;
            need(Math.min(bh, PH - MT - MB));
            fillRect(ML - 4, y - bh + SZ_SMALL, TW + 8, bh, C_CODE_BG);
            y -= 4;
            for (String line : codeLines) {
                need(SZ_SMALL * LH);
                textAt(tabExpand(line), fMono, SZ_SMALL, ML + 6, y, BLACK);
                y -= SZ_SMALL * LH;
            }
            gap(10);
        }

        void writeAside(String text) throws IOException {
            if (!notBlank(text)) return;
            flowLines(clean(text), fReg, SZ_SMALL, ML + 10, TW - 10, C_MUTED);
            gap(4);
        }

        void writeRule() throws IOException {
            gap(6);
            need(10);
            strokeLine(ML + TW * 0.2f, y, ML + TW * 0.8f, y, 0.75f, C_H2_LINE);
            gap(10);
        }

        // ── Lists ─────────────────────────────────────────────────────────────

        void writeBulletList(List<String> items) throws IOException {
            for (String item : items) {
                List<String> lines = wrap(clean(item), fReg, SZ_BODY, TW - 20);
                boolean first = true;
                for (String line : lines) {
                    need(SZ_BODY * LH);
                    if (first) {
                        textAt("\u2022", fReg, SZ_BODY, ML + 5, y, C_ACCENT);
                        first = false;
                    }
                    textAt(line, fReg, SZ_BODY, ML + 18, y, BLACK);
                    y -= SZ_BODY * LH;
                }
            }
            gap(4);
        }

        void writeNumberedList(List<String> items) throws IOException {
            int n = 1;
            for (String item : items) {
                List<String> lines = wrap(clean(item), fReg, SZ_BODY, TW - 28);
                boolean first = true;
                for (String line : lines) {
                    need(SZ_BODY * LH);
                    if (first) {
                        textAt(n + ".", fBold, SZ_BODY, ML + 4, y, C_ACCENT);
                        first = false;
                    }
                    textAt(line, fReg, SZ_BODY, ML + 26, y, BLACK);
                    y -= SZ_BODY * LH;
                }
                n++;
            }
            gap(4);
        }

        // ── Table ─────────────────────────────────────────────────────────────

        void writeTable(List<List<String>> rows) throws IOException {
            if (rows.isEmpty()) return;
            int cols   = rows.stream().mapToInt(List::size).max().orElse(1);
            float colW = TW / (float) cols;
            float rowH = SZ_BODY * LH + 10;
            boolean header = true;

            for (List<String> row : rows) {
                need(rowH);
                if (header) fillRect(ML, y - rowH + SZ_BODY * 0.25f, TW, rowH, C_TBL_HDR);

                for (int c = 0; c < cols; c++) {
                    float cx   = ML + c * colW;
                    String cell = c < row.size() ? clean(row.get(c)) : "";
                    String trimmed = truncateToWidth(cell, header ? fBold : fReg, SZ_BODY, colW - 8);
                    textAt(trimmed, header ? fBold : fReg, SZ_BODY, cx + 5, y, BLACK);
                    // Cell border
                    strokeRect(cx, y - rowH + SZ_BODY * 0.25f, colW, rowH, 0.5f, C_TBL_BDR);
                }
                y -= rowH;
                header = false;
            }
            gap(6);
        }

        // ── Low-level drawing ─────────────────────────────────────────────────

        /** Render text at (x, y) with the given colour. */
        private void textAt(String text, PDFont font, float size, float x, float atY, Color color)
                throws IOException {
            if (text == null || text.isEmpty()) return;
            cs.setNonStrokingColor(color);
            cs.beginText();
            cs.setFont(font, size);
            cs.newLineAtOffset(x, atY);
            cs.showText(sanitize(text));
            cs.endText();
            cs.setNonStrokingColor(BLACK);
        }

        /** Render text centred horizontally at atY. */
        private void textCentered(String text, PDFont font, float size, float atY, Color color)
                throws IOException {
            if (text == null || text.isEmpty()) return;
            float x = ML;
            try {
                float tw = font.getStringWidth(sanitize(text)) / 1000f * size;
                x = Math.max(ML, (PW - tw) / 2f);
            } catch (Exception ignored) {}
            textAt(text, font, size, x, atY, color);
        }

        /** Flow a string across multiple wrapped lines, advancing y. */
        private void flowLines(String text, PDFont font, float size,
                                float x, float width, Color color) throws IOException {
            for (String line : wrap(text, font, size, width)) {
                need(size * LH);
                textAt(line, font, size, x, y, color);
                y -= size * LH;
            }
        }

        private void fillRect(float x, float fy, float w, float h, Color color) throws IOException {
            cs.setNonStrokingColor(color);
            cs.addRect(x, fy, w, h);
            cs.fill();
            cs.setNonStrokingColor(BLACK);
        }

        private void strokeLine(float x1, float y1, float x2, float y2,
                                 float lineWidth, Color color) throws IOException {
            cs.setStrokingColor(color);
            cs.setLineWidth(lineWidth);
            cs.moveTo(x1, y1);
            cs.lineTo(x2, y2);
            cs.stroke();
            cs.setStrokingColor(BLACK);
            cs.setLineWidth(1f);
        }

        private void strokeRect(float x, float fy, float w, float h,
                                 float lineWidth, Color color) throws IOException {
            cs.setStrokingColor(color);
            cs.setLineWidth(lineWidth);
            cs.addRect(x, fy, w, h);
            cs.stroke();
            cs.setStrokingColor(BLACK);
            cs.setLineWidth(1f);
        }

        private void gap(float pts) { y -= pts; }

        private void need(float height) throws IOException {
            if (y - height < MB) newPage();
        }

        void close() throws IOException { closeStream(); }

        private void closeStream() throws IOException {
            if (cs != null) { cs.close(); cs = null; }
        }

        // ── Text utilities ────────────────────────────────────────────────────

        /** Word-wrap text to fit within maxWidth. Handles embedded newlines. */
        private List<String> wrap(String text, PDFont font, float size, float maxW) {
            if (text == null || text.isBlank()) return List.of();
            List<String> out = new ArrayList<>();
            for (String para : text.split("\n", -1)) {
                if (para.isBlank()) { out.add(""); continue; }
                String[] words = para.split("\\s+");
                StringBuilder cur = new StringBuilder();
                for (String word : words) {
                    if (word.isEmpty()) continue;
                    String test = cur.isEmpty() ? word : cur + " " + word;
                    try {
                        float w = font.getStringWidth(sanitize(test)) / 1000f * size;
                        if (w > maxW && !cur.isEmpty()) {
                            out.add(cur.toString());
                            cur = new StringBuilder(word);
                        } else {
                            cur = new StringBuilder(test);
                        }
                    } catch (Exception e) {
                        if (!cur.isEmpty()) cur.append(' ');
                        cur.append(word);
                    }
                }
                if (!cur.isEmpty()) out.add(cur.toString());
            }
            return out;
        }

        private String truncateToWidth(String text, PDFont font, float size, float maxW) {
            String s = sanitize(text);
            try {
                while (s.length() > 1 && font.getStringWidth(s) / 1000f * size > maxW)
                    s = s.substring(0, s.length() - 1);
            } catch (Exception ignored) {}
            return s;
        }

        /**
         * Sanitise for PDF output:
         *  - Keeps ALL Unicode code points (letters, CJK, Arabic, emoji, etc.)
         *  - Removes only C0/C1 control characters that would break a PDF stream
         *  - Expands tabs to 4 spaces
         */
        private String sanitize(String s) {
            if (s == null) return "";
            StringBuilder sb = new StringBuilder(s.length());
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == '\t') { sb.append("    "); continue; }
                if (cp == '\n' || cp == '\r') { sb.append(' '); continue; }
                if (cp < 0x20) continue;     // C0 control chars — strip
                if (cp == 0x7F) continue;    // DEL — strip
                if (cp >= 0x80 && cp <= 0x9F) continue;  // C1 control chars — strip
                sb.appendCodePoint(cp);      // all other Unicode: KEEP
            }
            return sb.toString();
        }

        private String clean(String s) {
            return s == null ? "" : s.strip();
        }

        private String tabExpand(String s) {
            return s == null ? "" : s.replace("\t", "    ");
        }

        private boolean notBlank(String s) {
            return s != null && !s.isBlank();
        }
    }

}
