package com.ebookconverter.service.parser;

import com.ebookconverter.exception.ParserException;
import com.ebookconverter.model.*;
import com.ebookconverter.model.enums.EPUBVersion;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Parser for EPUB 2 and EPUB 3 files.
 *
 * <p>Strategy:
 * <ol>
 *   <li>Open ZIP, read META-INF/container.xml to find OPF</li>
 *   <li>Parse OPF for metadata, manifest, and spine</li>
 *   <li>Parse NCX (EPUB2) or nav document (EPUB3) for TOC</li>
 *   <li>Load each spine item as a Chapter</li>
 *   <li>Register all images and CSS resources</li>
 *   <li>On any failure, fall back to {@link EpubRecoveryService}</li>
 * </ol>
 */
public class EpubParser extends AbstractParser {

    private static final Logger log = LoggerFactory.getLogger(EpubParser.class);
    private static final String CONTAINER_XML = "META-INF/container.xml";
    private static final String MIME_EPUB = "application/epub+zip";

    private final EpubRecoveryService recoveryService;

    public EpubParser(EpubRecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @Override
    public Set<InputFormat> getSupportedFormats() {
        return Set.of(InputFormat.EPUB2, InputFormat.EPUB3,
                InputFormat.EPUB_FIXED, InputFormat.EPUB_CORRUPT);
    }

    @Override
    public boolean canParse(Path filePath) {
        if (!isZipFile(filePath)) return false;
        String ext = getExtension(filePath);
        if ("epub".equals(ext)) return true;
        // Check for EPUB mime type entry inside ZIP
        try (ZipFile zip = new ZipFile(filePath.toFile())) {
            ZipEntry mimeEntry = zip.getEntry("mimetype");
            if (mimeEntry != null) {
                String mime = new String(zip.getInputStream(mimeEntry).readAllBytes(), StandardCharsets.UTF_8).trim();
                return MIME_EPUB.equals(mime);
            }
        } catch (IOException ignored) {}
        return false;
    }

    @Override
    public Book parse(Path filePath) {
        log.info("Parsing EPUB: {}", filePath);
        Book book = createBookShell(filePath);
        book.setSourceFormat(InputFormat.EPUB3);

        try (ZipFile zip = new ZipFile(filePath.toFile())) {
            // Step 1: find OPF path via container.xml
            String opfPath = findOpfPath(zip, book);
            if (opfPath == null) {
                log.warn("Could not locate OPF in {}, attempting recovery", filePath);
                book.setCorrupt(true);
                return recoveryService.recover(filePath, book);
            }

            // Step 2: parse OPF
            Document opfDoc = parseXmlEntry(zip, opfPath);
            if (opfDoc == null) {
                book.setCorrupt(true);
                return recoveryService.recover(filePath, book);
            }

            String opfDir = opfPath.contains("/") ? opfPath.substring(0, opfPath.lastIndexOf('/') + 1) : "";
            parseOpfMetadata(opfDoc, book);
            parseOpfVersion(opfDoc, book);
            Map<String, ManifestItem> manifest = parseManifest(opfDoc, opfDir);
            List<String> spine = parseSpine(opfDoc, manifest);
            book.setSpine(spine);
            book.getMetadata().setOpfPath(opfPath);

            // Step 3: parse TOC
            parseTOC(zip, opfDoc, manifest, opfDir, book);

            // Step 4: load chapters
            for (String itemHref : spine) {
                loadChapter(zip, itemHref, manifest, book);
            }

            // Step 5: register images and CSS
            registerResources(zip, manifest, book);

        } catch (IOException e) {
            log.error("Failed to open EPUB archive {}: {}", filePath, e.getMessage());
            book.setCorrupt(true);
            book.addWarning("Archive open failed: " + e.getMessage());
            return recoveryService.recover(filePath, book);
        }

        applyFallbackMetadata(book, filePath);
        book.setParsed(true);
        log.info("EPUB parsed successfully: {} chapters, {} images",
                book.getChapterCount(), book.getImageCount());
        return book;
    }

    // -------------------------------------------------------------------------

    private String findOpfPath(ZipFile zip, Book book) {
        ZipEntry containerEntry = zip.getEntry(CONTAINER_XML);
        if (containerEntry == null) {
            book.addWarning("Missing META-INF/container.xml");
            return scanForOpf(zip);
        }
        try {
            String xml = readEntry(zip, containerEntry);
            Document doc = Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
            Element rootfile = doc.selectFirst("rootfile[media-type=application/oebps-package+xml]");
            if (rootfile != null) {
                return rootfile.attr("full-path");
            }
            // Some containers use a different media-type attribute
            rootfile = doc.selectFirst("rootfile");
            if (rootfile != null) {
                return rootfile.attr("full-path");
            }
        } catch (Exception e) {
            log.warn("Could not parse container.xml: {}", e.getMessage());
        }
        return scanForOpf(zip);
    }

    private String scanForOpf(ZipFile zip) {
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.getName().endsWith(".opf")) {
                log.info("Found OPF by scan: {}", entry.getName());
                return entry.getName();
            }
        }
        return null;
    }

    private void parseOpfVersion(Document opfDoc, Book book) {
        Element packageEl = opfDoc.selectFirst("package");
        if (packageEl != null) {
            String version = packageEl.attr("version");
            EPUBVersion epubVersion = EPUBVersion.fromString(version);
            book.getMetadata().setEpubVersion(epubVersion);
            book.setSourceFormat(epubVersion == EPUBVersion.EPUB2 ? InputFormat.EPUB2 : InputFormat.EPUB3);
        }
    }

    private void parseOpfMetadata(Document opfDoc, Book book) {
        BookMetadata meta = book.getMetadata();
        Element metaEl = opfDoc.selectFirst("metadata");
        if (metaEl == null) {
            book.addWarning("OPF missing <metadata> element");
            return;
        }

        // Title
        Element titleEl = metaEl.selectFirst("dc|title, [property=dcterms:title]");
        if (titleEl == null) titleEl = metaEl.selectFirst("title");
        if (titleEl != null) meta.setTitle(safe(titleEl.text()));

        // Authors
        metaEl.select("dc|creator, creator").forEach(el -> meta.addAuthor(safe(el.text())));

        // Publisher
        Element pub = metaEl.selectFirst("dc|publisher, publisher");
        if (pub != null) meta.setPublisher(safe(pub.text()));

        // Language
        Element lang = metaEl.selectFirst("dc|language, language");
        if (lang != null) meta.setLanguage(safe(lang.text()));

        // Description
        Element desc = metaEl.selectFirst("dc|description, description");
        if (desc != null) meta.setDescription(safe(desc.text()));

        // Identifier
        Element id = metaEl.selectFirst("dc|identifier, identifier");
        if (id != null) {
            meta.setIdentifier(safe(id.text()));
            String scheme = id.attr("opf:scheme");
            if (!scheme.isBlank()) meta.setIdentifierType(scheme.toLowerCase());
        }

        // Date
        Element date = metaEl.selectFirst("dc|date, date");
        if (date != null) {
            try {
                String dateStr = safe(date.text());
                if (dateStr.length() >= 10) {
                    meta.setPublicationDate(LocalDate.parse(dateStr.substring(0, 10)));
                }
            } catch (Exception ignored) {}
        }

        // Subjects
        metaEl.select("dc|subject, subject").forEach(el -> meta.addSubject(safe(el.text())));

        // Cover image reference
        Element coverMeta = metaEl.selectFirst("meta[name=cover]");
        if (coverMeta != null) meta.setCoverImagePath(coverMeta.attr("content"));
    }

    private Map<String, ManifestItem> parseManifest(Document opfDoc, String opfDir) {
        Map<String, ManifestItem> manifest = new LinkedHashMap<>();
        Elements items = opfDoc.select("manifest > item");
        for (Element item : items) {
            String id = item.attr("id");
            String href = opfDir + item.attr("href");
            String mediaType = item.attr("media-type");
            String properties = item.attr("properties");
            ManifestItem mi = new ManifestItem(id, href, mediaType, properties);
            manifest.put(id, mi);
        }
        return manifest;
    }

    private List<String> parseSpine(Document opfDoc, Map<String, ManifestItem> manifest) {
        List<String> spine = new ArrayList<>();
        Elements itemrefs = opfDoc.select("spine > itemref");
        for (Element itemref : itemrefs) {
            String idref = itemref.attr("idref");
            ManifestItem item = manifest.get(idref);
            if (item != null) spine.add(item.href);
        }
        return spine;
    }

    private void parseTOC(ZipFile zip, Document opfDoc, Map<String, ManifestItem> manifest,
                          String opfDir, Book book) {
        // EPUB3: find nav document
        ManifestItem navItem = manifest.values().stream()
                .filter(i -> i.properties.contains("nav"))
                .findFirst().orElse(null);

        if (navItem != null) {
            parseNavDocument(zip, navItem.href, book);
            return;
        }

        // EPUB2: find NCX
        Element spineEl = opfDoc.selectFirst("spine[toc]");
        if (spineEl != null) {
            String ncxId = spineEl.attr("toc");
            ManifestItem ncxItem = manifest.get(ncxId);
            if (ncxItem != null) {
                parseNcx(zip, ncxItem.href, book);
            }
        } else {
            // Scan manifest for NCX
            manifest.values().stream()
                    .filter(i -> i.mediaType.contains("ncx"))
                    .findFirst()
                    .ifPresent(i -> parseNcx(zip, i.href, book));
        }
    }

    private void parseNavDocument(ZipFile zip, String href, Book book) {
        ZipEntry entry = zip.getEntry(href);
        if (entry == null) return;
        try {
            String html = readEntry(zip, entry);
            Document doc = Jsoup.parse(html);
            Element nav = doc.selectFirst("nav[epub|type=toc], nav[role=doc-toc], nav");
            if (nav == null) return;
            parseNavOl(nav.selectFirst("ol"), null, 0, book);
        } catch (Exception e) {
            log.warn("Failed to parse nav document {}: {}", href, e.getMessage());
        }
    }

    private void parseNavOl(Element ol, TOCEntry parent, int depth, Book book) {
        if (ol == null) return;
        for (Element li : ol.children()) {
            Element a = li.selectFirst("a");
            if (a == null) continue;
            TOCEntry entry = new TOCEntry(a.text(), a.attr("href"));
            entry.setDepth(depth);
            if (parent == null) {
                book.addTOCEntry(entry);
            } else {
                parent.addChild(entry);
            }
            Element childOl = li.selectFirst("ol");
            if (childOl != null) parseNavOl(childOl, entry, depth + 1, book);
        }
    }

    private void parseNcx(ZipFile zip, String href, Book book) {
        ZipEntry entry = zip.getEntry(href);
        if (entry == null) return;
        try {
            String xml = readEntry(zip, entry);
            Document doc = Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
            book.getMetadata().setNcxPath(href);
            Elements navPoints = doc.select("navMap > navPoint");
            for (Element np : navPoints) {
                parseNavPoint(np, null, 0, book);
            }
        } catch (Exception e) {
            log.warn("Failed to parse NCX {}: {}", href, e.getMessage());
        }
    }

    private void parseNavPoint(Element navPoint, TOCEntry parent, int depth, Book book) {
        String label = "";
        Element labelEl = navPoint.selectFirst("navLabel > text");
        if (labelEl != null) label = labelEl.text();

        String src = "";
        Element content = navPoint.selectFirst("content[src]");
        if (content != null) src = content.attr("src");

        TOCEntry entry = new TOCEntry(label, src);
        entry.setDepth(depth);
        try {
            entry.setPlayOrder(Integer.parseInt(navPoint.attr("playOrder")));
        } catch (NumberFormatException ignored) {}

        if (parent == null) {
            book.addTOCEntry(entry);
        } else {
            parent.addChild(entry);
        }
        for (Element child : navPoint.select("> navPoint")) {
            parseNavPoint(child, entry, depth + 1, book);
        }
    }

    private void loadChapter(ZipFile zip, String href, Map<String, ManifestItem> manifest, Book book) {
        ZipEntry entry = findEntry(zip, href);
        if (entry == null) {
            book.addWarning("Spine item not found in archive: " + href);
            return;
        }

        ManifestItem item = manifest.values().stream()
                .filter(i -> i.href.equals(href)).findFirst().orElse(null);
        boolean isNav = item != null && item.properties.contains("nav");

        try {
            String html = readEntry(zip, entry);
            Document doc = Jsoup.parse(html);

            String title = doc.title();
            if (title == null || title.isBlank()) {
                Element h1 = doc.selectFirst("h1, h2");
                title = h1 != null ? h1.text() : extractFilenameTitle(href);
            }

            Chapter chapter = new Chapter(href, title, href);
            chapter.setRawHtml(html);
            chapter.setNavigationDocument(isNav);

            // Extract plain text
            chapter.setPlainText(doc.body() != null ? doc.body().text() : "");

            // Extract content blocks
            extractContentBlocks(doc, chapter);

            book.addChapter(chapter);
        } catch (Exception e) {
            log.warn("Failed to load chapter {}: {}", href, e.getMessage());
            book.addWarning("Chapter load failed: " + href);
        }
    }

    private void extractContentBlocks(Document doc, Chapter chapter) {
        if (doc.body() == null) return;
        for (Element el : doc.body().children()) {
            Chapter.ContentBlock block = htmlElementToBlock(el);
            if (block != null) chapter.addContentBlock(block);
        }
    }

    private Chapter.ContentBlock htmlElementToBlock(Element el) {
        String tag = el.tagName().toLowerCase();
        return switch (tag) {
            case "h1" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_1, el.text());
            case "h2" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_2, el.text());
            case "h3" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_3, el.text());
            case "h4" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_4, el.text());
            case "h5" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_5, el.text());
            case "h6" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HEADING_6, el.text());
            case "p"  -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, el.text());
            case "blockquote" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.BLOCKQUOTE, el.text());
            case "pre", "code" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.CODE_BLOCK, el.text());
            case "hr" -> new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.HORIZONTAL_RULE, "");
            case "ul" -> buildListBlock(el, Chapter.ContentBlock.BlockType.UNORDERED_LIST);
            case "ol" -> buildListBlock(el, Chapter.ContentBlock.BlockType.ORDERED_LIST);
            case "table" -> buildTableBlock(el);
            default -> el.text().isBlank() ? null
                    : new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.PARAGRAPH, el.text());
        };
    }

    private Chapter.ContentBlock buildListBlock(Element el, Chapter.ContentBlock.BlockType type) {
        Chapter.ContentBlock block = new Chapter.ContentBlock(type, "");
        List<String> items = new ArrayList<>();
        el.select("li").forEach(li -> items.add(li.text()));
        block.setListItems(items);
        return block;
    }

    private Chapter.ContentBlock buildTableBlock(Element el) {
        Chapter.ContentBlock block = new Chapter.ContentBlock(Chapter.ContentBlock.BlockType.TABLE, "");
        List<List<String>> rows = new ArrayList<>();
        el.select("tr").forEach(tr -> {
            List<String> cells = new ArrayList<>();
            tr.select("td, th").forEach(cell -> cells.add(cell.text()));
            if (!cells.isEmpty()) rows.add(cells);
        });
        block.setTableRows(rows);
        return block;
    }

    private void registerResources(ZipFile zip, Map<String, ManifestItem> manifest, Book book) {
        for (ManifestItem item : manifest.values()) {
            if (item.mediaType.startsWith("image/")) {
                BookImage image = new BookImage(item.id, item.href, item.mediaType);
                // Mark cover
                if (item.id.equals(book.getMetadata().getCoverImagePath())
                        || item.properties.contains("cover-image")) {
                    image.setCoverImage(true);
                    book.getMetadata().setCoverImagePath(item.href);
                }
                book.addImage(image);
            } else if (item.mediaType.equals("text/css")) {
                ZipEntry entry = findEntry(zip, item.href);
                if (entry != null) {
                    try {
                        book.addCssFile(item.href, readEntry(zip, entry));
                    } catch (IOException ignored) {}
                }
            } else if (item.mediaType.contains("font") || item.href.matches(".*\\.(ttf|otf|woff2?)$")) {
                ZipEntry entry = findEntry(zip, item.href);
                if (entry != null) {
                    try {
                        book.addFont(item.href, zip.getInputStream(entry).readAllBytes());
                    } catch (IOException ignored) {}
                }
            }
        }
    }

    // ---- Helpers ----

    private Document parseXmlEntry(ZipFile zip, String path) {
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) return null;
        try {
            String xml = readEntry(zip, entry);
            return Jsoup.parse(xml, "", org.jsoup.parser.Parser.xmlParser());
        } catch (IOException e) {
            log.warn("Failed to parse XML entry {}: {}", path, e.getMessage());
            return null;
        }
    }

    private String readEntry(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream is = zip.getInputStream(entry)) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private ZipEntry findEntry(ZipFile zip, String href) {
        ZipEntry entry = zip.getEntry(href);
        if (entry != null) return entry;
        // Try URL-decoded path
        try {
            String decoded = java.net.URLDecoder.decode(href, StandardCharsets.UTF_8);
            return zip.getEntry(decoded);
        } catch (Exception e) {
            return null;
        }
    }

    private String extractFilenameTitle(String href) {
        String name = href.contains("/") ? href.substring(href.lastIndexOf('/') + 1) : href;
        int dot = name.lastIndexOf('.');
        name = dot > 0 ? name.substring(0, dot) : name;
        return name.replace('-', ' ').replace('_', ' ');
    }

    /** Internal record for manifest items. */
    private static class ManifestItem {
        final String id;
        final String href;
        final String mediaType;
        final String properties;

        ManifestItem(String id, String href, String mediaType, String properties) {
            this.id = id;
            this.href = href;
            this.mediaType = mediaType != null ? mediaType : "";
            this.properties = properties != null ? properties : "";
        }
    }
}
