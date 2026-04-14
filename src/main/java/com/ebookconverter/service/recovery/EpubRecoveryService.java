package com.ebookconverter.service.recovery;

import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.InputFormat;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/**
 * Recovery engine for corrupt EPUB files.
 *
 * <p>Recovery pipeline:
 * <ol>
 *   <li>ZIP entry scan — extract any readable content</li>
 *   <li>OPF reconstruction from any .opf found</li>
 *   <li>NCX / nav document reconstruction</li>
 *   <li>XHTML chapter extraction from any .html/.xhtml found</li>
 *   <li>Metadata reconstruction from any readable XML</li>
 *   <li>Image extraction from any image entries</li>
 *   <li>CSS extraction</li>
 * </ol>
 * Each step is independent — failure of one step does not abort the rest.</p>
 */
public class EpubRecoveryService implements RecoveryStrategy {

    private static final Logger log = LoggerFactory.getLogger(EpubRecoveryService.class);

    @Override
    public boolean canRecover(Path filePath) {
        // Can attempt if file is ZIP-like (EPUB is ZIP)
        try {
            byte[] magic = new byte[4];
            try (var is = Files.newInputStream(filePath)) {
                is.read(magic);
            }
            return magic[0] == 0x50 && magic[1] == 0x4B; // PK
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public Book recover(Path filePath, Book partialBook) {
        log.warn("Attempting EPUB recovery for: {}", filePath);
        partialBook.setCorrupt(true);
        partialBook.setWasRepaired(true);
        partialBook.setSourceFormat(InputFormat.EPUB_CORRUPT);

        // Step 1: backup damaged file metadata
        backupFileInfo(filePath, partialBook);

        // Step 2: try ZIP extraction
        Map<String, byte[]> entries = extractZipEntries(filePath, partialBook);

        if (entries.isEmpty()) {
            log.error("No entries could be extracted from {}", filePath);
            partialBook.addWarning("Complete recovery failure — no ZIP entries readable");
            partialBook.setParsed(true);
            return partialBook;
        }

        log.info("Recovered {} entries from corrupt EPUB", entries.size());
        partialBook.addRepairAction("Extracted " + entries.size() + " ZIP entries");

        // Step 3: attempt OPF reconstruction
        reconstructFromOpf(entries, partialBook);

        // Step 4: extract XHTML chapters
        extractXhtmlChapters(entries, partialBook);

        // Step 5: extract images
        extractImages(entries, partialBook);

        // Step 6: extract CSS
        extractCss(entries, partialBook);

        // Step 7: attempt metadata recovery from any XML
        if (partialBook.getMetadata().getTitle() == null
                || partialBook.getMetadata().getTitle().isBlank()) {
            reconstructMetadataFromXml(entries, partialBook);
        }

        // Step 8: apply filename as title if all else fails
        if (partialBook.getMetadata().getTitle() == null
                || partialBook.getMetadata().getTitle().isBlank()) {
            String name = filePath.getFileName().toString();
            int dot = name.lastIndexOf('.');
            partialBook.getMetadata().setTitle(dot > 0 ? name.substring(0, dot) : name);
            partialBook.addRepairAction("Title recovered from filename");
        }

        partialBook.setParsed(true);
        log.info("EPUB recovery completed: {} chapters, {} images recovered",
                partialBook.getChapterCount(), partialBook.getImageCount());
        return partialBook;
    }

    // -------------------------------------------------------------------------

    private void backupFileInfo(Path filePath, Book book) {
        try {
            book.getMetadata().setFileSizeBytes(Files.size(filePath));
        } catch (IOException ignored) {}
    }

    private Map<String, byte[]> extractZipEntries(Path filePath, Book book) {
        Map<String, byte[]> entries = new LinkedHashMap<>();

        // Try standard ZipFile first
        try (ZipFile zip = new ZipFile(filePath.toFile())) {
            Enumeration<? extends ZipEntry> zipEntries = zip.entries();
            while (zipEntries.hasMoreElements()) {
                ZipEntry entry = zipEntries.nextElement();
                if (entry.isDirectory()) continue;
                try (InputStream is = zip.getInputStream(entry)) {
                    entries.put(entry.getName(), is.readAllBytes());
                } catch (Exception e) {
                    book.addWarning("Could not read entry " + entry.getName() + ": " + e.getMessage());
                    log.debug("Skipping unreadable entry: {}", entry.getName());
                }
            }
            book.addRepairAction("ZIP opened successfully with standard reader");
            return entries;
        } catch (ZipException ze) {
            log.warn("Standard ZIP open failed ({}), trying recovery mode", ze.getMessage());
        } catch (IOException e) {
            log.error("IO error opening ZIP: {}", e.getMessage());
        }

        // Fallback: Apache Commons Compress with lenient mode
        try {
            org.apache.commons.compress.archivers.zip.ZipFile commonsZip =
                    new org.apache.commons.compress.archivers.zip.ZipFile(filePath.toFile());
            Enumeration<org.apache.commons.compress.archivers.zip.ZipArchiveEntry> zipEntries =
                    commonsZip.getEntries();
            while (zipEntries.hasMoreElements()) {
                org.apache.commons.compress.archivers.zip.ZipArchiveEntry entry = zipEntries.nextElement();
                if (entry.isDirectory()) continue;
                try (InputStream is = commonsZip.getInputStream(entry)) {
                    entries.put(entry.getName(), is.readAllBytes());
                } catch (Exception e) {
                    book.addWarning("Commons ZIP: could not read " + entry.getName());
                }
            }
            commonsZip.close();
            book.addRepairAction("ZIP opened in Commons Compress recovery mode");
        } catch (Exception e) {
            log.error("Commons Compress ZIP open also failed: {}", e.getMessage());
            book.addWarning("All ZIP recovery methods failed: " + e.getMessage());
        }

        return entries;
    }

    private void reconstructFromOpf(Map<String, byte[]> entries, Book book) {
        entries.entrySet().stream()
                .filter(e -> e.getKey().endsWith(".opf"))
                .findFirst()
                .ifPresent(e -> {
                    try {
                        String xml = new String(e.getValue(), StandardCharsets.UTF_8);
                        Document doc = Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());

                        // Title
                        Element titleEl = doc.selectFirst("dc|title, title");
                        if (titleEl != null) book.getMetadata().setTitle(titleEl.text());

                        // Author
                        doc.select("dc|creator, creator")
                                .forEach(el -> book.getMetadata().addAuthor(el.text()));

                        // Publisher
                        Element pubEl = doc.selectFirst("dc|publisher, publisher");
                        if (pubEl != null) book.getMetadata().setPublisher(pubEl.text());

                        // Language
                        Element langEl = doc.selectFirst("dc|language, language");
                        if (langEl != null) book.getMetadata().setLanguage(langEl.text());

                        book.addRepairAction("OPF metadata recovered from " + e.getKey());
                    } catch (Exception ex) {
                        book.addWarning("OPF reconstruction failed: " + ex.getMessage());
                    }
                });
    }

    private void extractXhtmlChapters(Map<String, byte[]> entries, Book book) {
        List<Map.Entry<String, byte[]>> htmlEntries = entries.entrySet().stream()
                .filter(e -> {
                    String key = e.getKey().toLowerCase();
                    return key.endsWith(".xhtml") || key.endsWith(".html") || key.endsWith(".htm");
                })
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .toList();

        for (Map.Entry<String, byte[]> entry : htmlEntries) {
            try {
                String html = new String(entry.getValue(), StandardCharsets.UTF_8);
                Document doc = Jsoup.parse(html);

                String title = doc.title();
                if (title == null || title.isBlank()) {
                    Element h1 = doc.selectFirst("h1, h2");
                    title = h1 != null ? h1.text() : filenameToTitle(entry.getKey());
                }

                String href = entry.getKey();
                Chapter chapter = new Chapter(href, title, href);
                chapter.setRawHtml(html);
                chapter.setPlainText(doc.body() != null ? doc.body().text() : "");
                book.addChapter(chapter);

            } catch (Exception e) {
                book.addWarning("Could not parse chapter " + entry.getKey() + ": " + e.getMessage());
            }
        }

        if (!htmlEntries.isEmpty()) {
            book.addRepairAction("Recovered " + htmlEntries.size() + " chapters from raw XHTML/HTML entries");
        }
    }

    private void extractImages(Map<String, byte[]> entries, Book book) {
        int count = 0;
        for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
            String key = entry.getKey().toLowerCase();
            String mimeType = null;
            if (key.endsWith(".jpg") || key.endsWith(".jpeg")) mimeType = "image/jpeg";
            else if (key.endsWith(".png"))  mimeType = "image/png";
            else if (key.endsWith(".gif"))  mimeType = "image/gif";
            else if (key.endsWith(".svg"))  mimeType = "image/svg+xml";
            else if (key.endsWith(".webp")) mimeType = "image/webp";

            if (mimeType != null) {
                BookImage image = new BookImage(entry.getKey(), entry.getKey(), mimeType);
                image.setData(entry.getValue());
                image.setSizeBytes(entry.getValue().length);
                book.addImage(image);
                count++;
            }
        }
        if (count > 0) book.addRepairAction("Recovered " + count + " images");
    }

    private void extractCss(Map<String, byte[]> entries, Book book) {
        entries.entrySet().stream()
                .filter(e -> e.getKey().toLowerCase().endsWith(".css"))
                .forEach(e -> {
                    String css = new String(e.getValue(), StandardCharsets.UTF_8);
                    book.addCssFile(e.getKey(), css);
                });
    }

    private void reconstructMetadataFromXml(Map<String, byte[]> entries, Book book) {
        entries.entrySet().stream()
                .filter(e -> e.getKey().toLowerCase().endsWith(".xml"))
                .findFirst()
                .ifPresent(e -> {
                    try {
                        String xml = new String(e.getValue(), StandardCharsets.UTF_8);
                        Document doc = Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
                        Element titleEl = doc.selectFirst("title, dc:title, dc|title");
                        if (titleEl != null && !titleEl.text().isBlank()) {
                            book.getMetadata().setTitle(titleEl.text());
                            book.addRepairAction("Title reconstructed from XML: " + e.getKey());
                        }
                    } catch (Exception ignored) {}
                });
    }

    private String filenameToTitle(String href) {
        String name = href.contains("/") ? href.substring(href.lastIndexOf('/') + 1) : href;
        int dot = name.lastIndexOf('.');
        name = dot > 0 ? name.substring(0, dot) : name;
        return name.replace('-', ' ').replace('_', ' ');
    }
}
