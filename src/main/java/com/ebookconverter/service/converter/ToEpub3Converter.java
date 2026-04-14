package com.ebookconverter.service.converter;

import com.ebookconverter.exception.ConversionException;
import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.OutputFormat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.*;

/**
 * Converts a normalized Book model to EPUB 3 format.
 * Writes a well-formed EPUB ZIP archive with OPF, nav doc, and XHTML chapters.
 */
public class ToEpub3Converter extends AbstractConverter {

    @Override
    public Set<OutputFormat> getSupportedOutputFormats() {
        return Set.of(OutputFormat.EPUB3, OutputFormat.EPUB_ACCESSIBLE);
    }

    @Override
    public void convert(Book book, Path outputPath) {
        log.info("Converting to EPUB3: {}", outputPath);
        ensureOutputDirectory(outputPath);

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(outputPath))) {
            zos.setMethod(ZipOutputStream.DEFLATED);
            zos.setLevel(Deflater.BEST_COMPRESSION);

            // 1. mimetype (must be first, uncompressed)
            ZipEntry mimeEntry = new ZipEntry("mimetype");
            mimeEntry.setMethod(ZipEntry.STORED);
            byte[] mimeBytes = "application/epub+zip".getBytes(StandardCharsets.UTF_8);
            mimeEntry.setSize(mimeBytes.length);
            mimeEntry.setCrc(crc32(mimeBytes));
            zos.putNextEntry(mimeEntry);
            zos.write(mimeBytes);
            zos.closeEntry();

            // 2. META-INF/container.xml
            writeEntry(zos, "META-INF/container.xml", buildContainerXml());

            // 3. OEBPS/content.opf
            writeEntry(zos, "OEBPS/content.opf", buildOpf(book));

            // 4. OEBPS/nav.xhtml
            writeEntry(zos, "OEBPS/nav.xhtml", buildNavDocument(book));

            // 5. OEBPS/css/style.css
            writeEntry(zos, "OEBPS/css/style.css", buildDefaultCss());

            // 6. Chapter files
            for (int i = 0; i < book.getChapters().size(); i++) {
                Chapter chapter = book.getChapters().get(i);
                if (chapter.isNavigationDocument()) continue;
                String filename = "OEBPS/text/chapter-" + (i + 1) + ".xhtml";
                writeEntry(zos, filename, buildChapterXhtml(chapter, book));
            }

            // 7. Images
            for (BookImage image : book.getImages().values()) {
                if (image.getData() != null && image.getData().length > 0) {
                    String imgPath = "OEBPS/images/" + sanitizeFilename(image.getHref());
                    writeRawEntry(zos, imgPath, image.getData());
                }
            }

            // 8. Fonts
            for (Map.Entry<String, byte[]> font : book.getFonts().entrySet()) {
                String fontPath = "OEBPS/fonts/" + sanitizeFilename(font.getKey());
                writeRawEntry(zos, fontPath, font.getValue());
            }

        } catch (IOException e) {
            throw new ConversionException("EPUB3 conversion failed: " + e.getMessage(), e);
        }

        log.info("EPUB3 written to: {}", outputPath);
    }

    // -------------------------------------------------------------------------

    private String buildContainerXml() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf"
                              media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """;
    }

    private String buildOpf(Book book) {
        BookMetadata meta = book.getMetadata();
        StringBuilder sb = new StringBuilder();
        sb.append("""
                <?xml version="1.0" encoding="UTF-8"?>
                <package version="3.0" xmlns="http://www.idpf.org/2007/opf"
                         unique-identifier="uid" xml:lang="%s">
                """.formatted(safe(meta.getLanguage(), "en")));

        // Metadata
        sb.append("  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n");
        sb.append("    <dc:title>").append(escapeXml(meta.getDisplayTitle())).append("</dc:title>\n");
        sb.append("    <dc:language>").append(safe(meta.getLanguage(), "en")).append("</dc:language>\n");
        sb.append("    <dc:identifier id=\"uid\">")
                .append(safe(meta.getIdentifier(), "urn:uuid:" + UUID.randomUUID())).append("</dc:identifier>\n");
        for (String author : meta.getAuthors()) {
            sb.append("    <dc:creator>").append(escapeXml(author)).append("</dc:creator>\n");
        }
        if (meta.getPublisher() != null)
            sb.append("    <dc:publisher>").append(escapeXml(meta.getPublisher())).append("</dc:publisher>\n");
        if (meta.getDescription() != null)
            sb.append("    <dc:description>").append(escapeXml(meta.getDescription())).append("</dc:description>\n");
        for (String subject : meta.getSubjects())
            sb.append("    <dc:subject>").append(escapeXml(subject)).append("</dc:subject>\n");
        sb.append("    <meta property=\"dcterms:modified\">")
                .append(java.time.Instant.now().toString()).append("</meta>\n");
        sb.append("  </metadata>\n");

        // Manifest
        sb.append("  <manifest>\n");
        sb.append("    <item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>\n");
        sb.append("    <item id=\"css\" href=\"css/style.css\" media-type=\"text/css\"/>\n");

        List<Chapter> chapters = book.getChapters();
        for (int i = 0; i < chapters.size(); i++) {
            Chapter ch = chapters.get(i);
            if (ch.isNavigationDocument()) continue;
            sb.append("    <item id=\"ch").append(i + 1)
                    .append("\" href=\"text/chapter-").append(i + 1)
                    .append(".xhtml\" media-type=\"application/xhtml+xml\"/>\n");
        }

        int imgIdx = 0;
        for (BookImage image : book.getImages().values()) {
            if (image.getData() != null) {
                sb.append("    <item id=\"img").append(imgIdx++)
                        .append("\" href=\"images/").append(sanitizeFilename(image.getHref()))
                        .append("\" media-type=\"").append(image.getMimeType()).append("\"");
                if (image.isCoverImage()) sb.append(" properties=\"cover-image\"");
                sb.append("/>\n");
            }
        }
        sb.append("  </manifest>\n");

        // Spine
        sb.append("  <spine>\n");
        for (int i = 0; i < chapters.size(); i++) {
            if (!chapters.get(i).isNavigationDocument())
                sb.append("    <itemref idref=\"ch").append(i + 1).append("\"/>\n");
        }
        sb.append("  </spine>\n");
        sb.append("</package>\n");
        return sb.toString();
    }

    private String buildNavDocument(Book book) {
        StringBuilder sb = new StringBuilder();
        sb.append("""
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml"
                      xmlns:epub="http://www.idpf.org/2007/ops" xml:lang="en">
                <head>
                  <meta charset="UTF-8"/>
                  <title>Table of Contents</title>
                  <link rel="stylesheet" href="../css/style.css"/>
                </head>
                <body>
                  <nav epub:type="toc" id="toc">
                    <h1>Table of Contents</h1>
                    <ol>
                """);

        List<Chapter> chapters = book.getChapters();
        for (int i = 0; i < chapters.size(); i++) {
            Chapter ch = chapters.get(i);
            if (ch.isNavigationDocument()) continue;
            sb.append("      <li><a href=\"text/chapter-").append(i + 1).append(".xhtml\">")
                    .append(escapeXml(ch.getTitle() != null ? ch.getTitle() : "Chapter " + (i + 1)))
                    .append("</a></li>\n");
        }

        sb.append("""
                    </ol>
                  </nav>
                </body>
                </html>
                """);
        return sb.toString();
    }

    private String buildChapterXhtml(Chapter chapter, Book book) {
        String title = chapter.getTitle() != null ? chapter.getTitle() : "Chapter";
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml" xml:lang="%s">
                <head>
                  <meta charset="UTF-8"/>
                  <title>%s</title>
                  <link rel="stylesheet" href="../css/style.css"/>
                </head>
                <body>
                %s
                </body>
                </html>
                """.formatted(
                safe(book.getMetadata().getLanguage(), "en"),
                escapeXml(title),
                chapterToHtml(chapter)
        );
    }

    private String buildDefaultCss() {
        return """
                body {
                    font-family: Georgia, 'Times New Roman', serif;
                    font-size: 1em;
                    line-height: 1.6;
                    margin: 5% 10%;
                    color: #111;
                }
                h1, h2, h3, h4, h5, h6 {
                    font-family: Arial, Helvetica, sans-serif;
                    color: #222;
                    margin-top: 1.5em;
                    margin-bottom: 0.5em;
                }
                p { margin: 0.5em 0; text-indent: 1.5em; }
                blockquote {
                    margin: 1em 2em;
                    padding: 0.5em 1em;
                    border-left: 4px solid #ccc;
                    font-style: italic;
                }
                pre, code {
                    font-family: 'Courier New', monospace;
                    font-size: 0.9em;
                    background: #f5f5f5;
                    padding: 0.2em 0.4em;
                }
                pre { padding: 1em; overflow-x: auto; }
                table { border-collapse: collapse; width: 100%; }
                th, td { border: 1px solid #ddd; padding: 0.5em; text-align: left; }
                th { background: #f0f0f0; font-weight: bold; }
                img { max-width: 100%; height: auto; }
                """;
    }

    // ---- Helpers ----

    private void writeEntry(ZipOutputStream zos, String name, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        zos.putNextEntry(new ZipEntry(name));
        zos.write(bytes);
        zos.closeEntry();
    }

    private void writeRawEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(data);
        zos.closeEntry();
    }

    private String sanitizeFilename(String href) {
        if (href == null) return "unknown";
        String name = href.contains("/") ? href.substring(href.lastIndexOf('/') + 1) : href;
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String escapeXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private String safe(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value : fallback;
    }

    private long crc32(byte[] data) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(data);
        return crc.getValue();
    }
}
