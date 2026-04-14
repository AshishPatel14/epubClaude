package com.ebookconverter.ui.dialog;

import com.ebookconverter.model.Book;
import com.ebookconverter.model.BookMetadata;
import com.ebookconverter.model.Chapter;
import com.ebookconverter.service.parser.ParserFactory;
import com.ebookconverter.service.recovery.EpubRecoveryService;
import com.ebookconverter.ui.UIConstants;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Modal dialog that parses a source file in the background and renders
 * a split-pane preview: metadata sidebar on the left, HTML content on the right.
 */
public class FilePreviewDialog extends JDialog {

    private static final int  W = 1100;
    private static final int  H = 760;
    private static final int  SIDEBAR_W = 240;

    private final Path filePath;

    // UI components populated after parsing
    private JPanel     metaPanel;
    private JEditorPane contentPane;
    private JLabel     statusLabel;
    private JProgressBar loadingBar;
    private JPanel     loadingOverlay;
    private JPanel     contentHolder;

    public FilePreviewDialog(Window owner, Path filePath) {
        super(owner, "File Preview — " + filePath.getFileName(), ModalityType.APPLICATION_MODAL);
        this.filePath = filePath;
        buildUI();
        pack();
        setSize(W, H);
        setLocationRelativeTo(owner);
        // Esc closes
        getRootPane().registerKeyboardAction(
            e -> dispose(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW
        );
        startParsing();
    }

    // ── UI construction ───────────────────────────────────────────────────────

    private void buildUI() {
        setLayout(new BorderLayout());
        getContentPane().setBackground(UIConstants.CONTENT_BG);

        add(buildTitleBar(), BorderLayout.NORTH);
        add(buildMainArea(), BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
    }

    private JPanel buildTitleBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(UIConstants.HEADER_BG);
        bar.setBorder(new EmptyBorder(0, 20, 0, 20));
        bar.setPreferredSize(new Dimension(0, 50));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);

        // Format badge
        String ext = extension(filePath).toUpperCase();
        JLabel badge = new JLabel("  " + ext + "  ");
        badge.setFont(UIConstants.FONT_NAV_SECT);
        badge.setOpaque(true);
        badge.setBackground(UIConstants.SIDEBAR_ACCENT);
        badge.setForeground(Color.WHITE);
        badge.setBorder(new EmptyBorder(3, 6, 3, 6));

        JLabel fname = new JLabel(filePath.getFileName().toString());
        fname.setFont(UIConstants.FONT_SUBHEADING);
        fname.setForeground(UIConstants.TEXT_ON_DARK);

        left.add(badge);
        left.add(fname);
        bar.add(left, BorderLayout.WEST);

        // File size
        try {
            long size = Files.size(filePath);
            JLabel szLbl = new JLabel(formatSize(size));
            szLbl.setFont(UIConstants.FONT_SMALL);
            szLbl.setForeground(UIConstants.SIDEBAR_MUTED);
            bar.add(szLbl, BorderLayout.EAST);
        } catch (Exception ignored) {}

        return bar;
    }

    private JPanel buildMainArea() {
        JPanel area = new JPanel(new BorderLayout());
        area.setBackground(UIConstants.CONTENT_BG);

        // ── Sidebar (metadata) ────────────────────────────────────────────────
        metaPanel = new JPanel();
        metaPanel.setLayout(new BoxLayout(metaPanel, BoxLayout.Y_AXIS));
        metaPanel.setBackground(UIConstants.CARD_BG);
        metaPanel.setBorder(new EmptyBorder(16, 14, 16, 14));
        metaPanel.setPreferredSize(new Dimension(SIDEBAR_W, 0));

        JLabel metaTitle = new JLabel("File Information");
        metaTitle.setFont(UIConstants.FONT_NAV_BOLD);
        metaTitle.setForeground(UIConstants.TEXT_PRIMARY);
        metaTitle.setAlignmentX(LEFT_ALIGNMENT);
        metaTitle.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        metaPanel.add(metaTitle);
        metaPanel.add(Box.createVerticalStrut(10));

        JScrollPane metaScroll = new JScrollPane(metaPanel,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        metaScroll.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UIConstants.CARD_BORDER));
        metaScroll.getViewport().setBackground(UIConstants.CARD_BG);
        metaScroll.setPreferredSize(new Dimension(SIDEBAR_W, 0));

        // ── Content area ──────────────────────────────────────────────────────
        contentHolder = new JPanel(new CardLayout());
        contentHolder.setBackground(UIConstants.CONTENT_BG);

        // Loading card
        loadingOverlay = buildLoadingCard();
        contentHolder.add(loadingOverlay, "loading");

        // Content card
        contentPane = new JEditorPane("text/html", "");
        contentPane.setEditable(false);
        contentPane.setBackground(Color.WHITE);
        contentPane.setBorder(new EmptyBorder(20, 28, 20, 28));
        contentPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        contentPane.setFont(new Font("Georgia", Font.PLAIN, 13));

        JScrollPane contentScroll = new JScrollPane(contentPane);
        contentScroll.setBorder(null);
        contentScroll.getViewport().setBackground(Color.WHITE);
        contentHolder.add(contentScroll, "content");

        // Split
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, metaScroll, contentHolder);
        split.setDividerLocation(SIDEBAR_W);
        split.setDividerSize(1);
        split.setBorder(null);
        split.setEnabled(false);

        area.add(split, BorderLayout.CENTER);
        return area;
    }

    private JPanel buildLoadingCard() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(UIConstants.CONTENT_BG);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = GridBagConstraints.RELATIVE;
        g.insets = new Insets(6, 0, 6, 0);
        g.anchor = GridBagConstraints.CENTER;

        JLabel icon = new JLabel("\u23F3");  // ⏳
        icon.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 32));
        p.add(icon, g);

        statusLabel = new JLabel("Parsing file…");
        statusLabel.setFont(UIConstants.FONT_SUBHEADING);
        statusLabel.setForeground(UIConstants.TEXT_SECONDARY);
        p.add(statusLabel, g);

        loadingBar = new JProgressBar();
        loadingBar.setIndeterminate(true);
        loadingBar.setPreferredSize(new Dimension(280, 8));
        loadingBar.setForeground(UIConstants.CLR_BLUE);
        loadingBar.setBorderPainted(false);
        p.add(loadingBar, g);

        return p;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        bar.setBackground(UIConstants.CONTENT_BG);
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UIConstants.CARD_BORDER));

        JButton closeBtn = UIConstants.primaryButton("Close Preview");
        closeBtn.addActionListener(e -> dispose());
        bar.add(closeBtn);
        return bar;
    }

    // ── Async parsing ─────────────────────────────────────────────────────────

    private void startParsing() {
        showCard("loading");
        SwingWorker<Book, String> worker = new SwingWorker<>() {
            @Override
            protected Book doInBackground() throws Exception {
                publish("Detecting file format…");
                ParserFactory factory = new ParserFactory(new EpubRecoveryService());
                var parser = factory.getParser(filePath)
                        .orElseThrow(() -> new Exception("No parser available for this file type."));
                publish("Parsing " + filePath.getFileName() + "…");
                return parser.parse(filePath);
            }

            @Override
            protected void process(List<String> chunks) {
                if (!chunks.isEmpty())
                    statusLabel.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    Book book = get();
                    populateSidebar(book.getMetadata(), book.getChapters().size());
                    contentPane.setText(buildHtml(book));
                    contentPane.setCaretPosition(0);
                    showCard("content");
                } catch (Exception ex) {
                    statusLabel.setText("Preview failed: " + rootCause(ex));
                    loadingBar.setIndeterminate(false);
                    loadingBar.setForeground(UIConstants.CLR_RED);
                }
            }
        };
        worker.execute();
    }

    private void showCard(String name) {
        ((CardLayout) contentHolder.getLayout()).show(contentHolder, name);
    }

    // ── Metadata sidebar ──────────────────────────────────────────────────────

    private void populateSidebar(BookMetadata meta, int chapterCount) {
        // Title
        addMetaSection("Title");
        addMetaValue(meta.getDisplayTitle());
        addSpacer();

        // Author(s)
        if (!meta.getAuthors().isEmpty()) {
            addMetaSection("Author");
            addMetaValue(meta.getDisplayAuthors());
            addSpacer();
        }

        // Publisher
        if (notBlank(meta.getPublisher())) {
            addMetaSection("Publisher");
            addMetaValue(meta.getPublisher());
            addSpacer();
        }

        // Language
        if (notBlank(meta.getLanguage())) {
            addMetaSection("Language");
            addMetaValue(meta.getLanguage().toUpperCase());
            addSpacer();
        }

        // Format / input type
        addMetaSection("Format");
        addMetaValue(meta.getMimeType() != null ? meta.getMimeType() : extension(filePath).toUpperCase());
        addSpacer();

        // Chapters
        addMetaSection("Chapters");
        addMetaValue(String.valueOf(chapterCount));
        addSpacer();

        // Pages (PDF)
        if (meta.getPageCount() > 0) {
            addMetaSection("Pages");
            addMetaValue(String.valueOf(meta.getPageCount()));
            addSpacer();
        }

        // File size
        try {
            addMetaSection("File Size");
            addMetaValue(formatSize(Files.size(filePath)));
            addSpacer();
        } catch (Exception ignored) {}

        // Publication date
        if (meta.getPublicationDate() != null) {
            addMetaSection("Published");
            addMetaValue(meta.getPublicationDate().toString());
            addSpacer();
        }

        // Identifier (ISBN etc.)
        if (notBlank(meta.getIdentifier())) {
            addMetaSection(meta.getIdentifierType() != null
                ? meta.getIdentifierType().toUpperCase() : "Identifier");
            addMetaValue(meta.getIdentifier());
            addSpacer();
        }

        // Subjects / tags
        if (!meta.getSubjects().isEmpty()) {
            addMetaSection("Subjects");
            for (String s : meta.getSubjects()) addTag(s);
            addSpacer();
        }

        // Description
        if (notBlank(meta.getDescription())) {
            addMetaSection("Description");
            addMetaDescription(meta.getDescription());
        }

        metaPanel.add(Box.createVerticalGlue());
        metaPanel.revalidate();
    }

    private void addMetaSection(String label) {
        JLabel l = new JLabel(label.toUpperCase());
        l.setFont(UIConstants.FONT_METRIC_SM);
        l.setForeground(UIConstants.TEXT_MUTED);
        l.setAlignmentX(LEFT_ALIGNMENT);
        metaPanel.add(l);
    }

    private void addMetaValue(String value) {
        JLabel l = new JLabel("<html><body style='width:" + (SIDEBAR_W - 32) + "px'>"
                + escapeHtml(value) + "</body></html>");
        l.setFont(UIConstants.FONT_BODY);
        l.setForeground(UIConstants.TEXT_PRIMARY);
        l.setAlignmentX(LEFT_ALIGNMENT);
        metaPanel.add(l);
    }

    private void addMetaDescription(String text) {
        JTextArea ta = new JTextArea(text);
        ta.setFont(UIConstants.FONT_SMALL);
        ta.setForeground(UIConstants.TEXT_SECONDARY);
        ta.setBackground(UIConstants.CARD_BG);
        ta.setEditable(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setMaximumSize(new Dimension(SIDEBAR_W - 28, Integer.MAX_VALUE));
        ta.setAlignmentX(LEFT_ALIGNMENT);
        metaPanel.add(ta);
    }

    private void addTag(String text) {
        JLabel tag = new JLabel("  " + escapeHtml(text) + "  ");
        tag.setFont(UIConstants.FONT_SMALL);
        tag.setOpaque(true);
        tag.setBackground(UIConstants.BADGE_INFO_BG);
        tag.setForeground(UIConstants.BADGE_INFO_FG);
        tag.setBorder(new EmptyBorder(2, 4, 2, 4));
        tag.setAlignmentX(LEFT_ALIGNMENT);
        metaPanel.add(tag);
        metaPanel.add(Box.createVerticalStrut(3));
    }

    private void addSpacer() {
        metaPanel.add(Box.createVerticalStrut(10));
    }

    // ── HTML generation ───────────────────────────────────────────────────────

    private String buildHtml(Book book) {
        BookMetadata meta = book.getMetadata();
        StringBuilder sb = new StringBuilder();
        sb.append(htmlHead());
        sb.append("<body>");

        // Document title
        sb.append("<div class='book-title'>")
          .append(esc(meta.getDisplayTitle()))
          .append("</div>");
        if (!meta.getAuthors().isEmpty()) {
            sb.append("<div class='book-author'>")
              .append(esc(meta.getDisplayAuthors()))
              .append("</div>");
        }
        sb.append("<hr class='title-rule'/>");

        // Chapters
        int chNum = 0;
        for (Chapter ch : book.getChapters()) {
            if (ch.isNavigationDocument()) continue;
            chNum++;
            sb.append("<div class='chapter'>");

            String chTitle = notBlank(ch.getTitle()) ? ch.getTitle()
                           : ("Chapter " + chNum);
            sb.append("<h1>").append(esc(chTitle)).append("</h1>");

            for (Chapter.ContentBlock blk : ch.getContentBlocks()) {
                appendBlock(sb, blk);
            }
            sb.append("</div>");
        }

        if (chNum == 0) {
            sb.append("<p class='empty-msg'>No preview content available for this file.</p>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    private String htmlHead() {
        return "<!DOCTYPE html><html><head><style>"
            + "body{font-family:Georgia,'Times New Roman',serif;font-size:13px;"
            + "color:#1a1a2e;margin:0;padding:0;background:#fff;}"
            + ".book-title{font-size:22px;font-weight:bold;color:#0d1b3e;"
            + "margin-bottom:4px;line-height:1.3;}"
            + ".book-author{font-size:14px;color:#555;margin-bottom:10px;}"
            + "hr.title-rule{border:none;border-top:2px solid #2d5ede;"
            + "margin:10px 0 20px 0;}"
            + ".chapter{margin-bottom:28px;}"
            + "h1{font-size:19px;color:#0d1b3e;margin:20px 0 8px 0;"
            + "padding-bottom:5px;border-bottom:2px solid #2d5ede;}"
            + "h2{font-size:16px;color:#1a2a6c;margin:16px 0 6px 0;}"
            + "h3{font-size:14px;color:#243b8f;margin:12px 0 4px 0;}"
            + "h4,h5,h6{font-size:13px;font-weight:bold;color:#303f9f;margin:10px 0 4px 0;}"
            + "p{margin:0 0 10px 0;line-height:1.65;}"
            + "pre{background:#f4f5f7;border-left:3px solid #3d5afe;"
            + "padding:10px 14px;font-family:Consolas,monospace;font-size:11px;"
            + "white-space:pre-wrap;margin:8px 0;overflow-x:auto;}"
            + "code{font-family:Consolas,monospace;font-size:11px;"
            + "background:#f4f5f7;padding:1px 4px;}"
            + "blockquote{border-left:4px solid #8fa8e8;margin:8px 0 8px 16px;"
            + "padding:6px 14px;color:#444;font-style:italic;}"
            + "ul,ol{padding-left:22px;margin:6px 0 10px 0;line-height:1.7;}"
            + "li{margin-bottom:3px;}"
            + "table{border-collapse:collapse;width:100%;margin:10px 0;}"
            + "th{background:#e8eaf6;border:1px solid #c5cae9;padding:7px 10px;"
            + "text-align:left;font-weight:bold;font-size:12px;}"
            + "td{border:1px solid #e0e0e0;padding:5px 10px;font-size:12px;}"
            + "tr:nth-child(even) td{background:#f9f9fc;}"
            + "aside,.aside{background:#fff8e1;border-left:4px solid #ffc107;"
            + "padding:8px 14px;margin:8px 0;font-size:12px;color:#555;}"
            + ".empty-msg{color:#999;font-style:italic;font-size:14px;margin-top:40px;text-align:center;}"
            + "</style></head>";
    }

    private void appendBlock(StringBuilder sb, Chapter.ContentBlock blk) {
        String c = blk.getContent();
        switch (blk.getType()) {
            case HEADING_1 -> sb.append("<h1>").append(esc(c)).append("</h1>");
            case HEADING_2 -> sb.append("<h2>").append(esc(c)).append("</h2>");
            case HEADING_3 -> sb.append("<h3>").append(esc(c)).append("</h3>");
            case HEADING_4 -> sb.append("<h4>").append(esc(c)).append("</h4>");
            case HEADING_5 -> sb.append("<h5>").append(esc(c)).append("</h5>");
            case HEADING_6 -> sb.append("<h6>").append(esc(c)).append("</h6>");
            case PARAGRAPH  -> { if (notBlank(c)) sb.append("<p>").append(esc(c)).append("</p>"); }
            case BLOCKQUOTE -> sb.append("<blockquote>").append(esc(c)).append("</blockquote>");
            case CODE_BLOCK -> sb.append("<pre>").append(esc(c)).append("</pre>");
            case FOOTNOTE, ASIDE -> sb.append("<div class='aside'>").append(esc(c)).append("</div>");
            case HORIZONTAL_RULE -> sb.append("<hr/>");
            case UNORDERED_LIST -> {
                if (blk.getListItems() != null && !blk.getListItems().isEmpty()) {
                    sb.append("<ul>");
                    for (String item : blk.getListItems())
                        sb.append("<li>").append(esc(item)).append("</li>");
                    sb.append("</ul>");
                }
            }
            case ORDERED_LIST -> {
                if (blk.getListItems() != null && !blk.getListItems().isEmpty()) {
                    sb.append("<ol>");
                    for (String item : blk.getListItems())
                        sb.append("<li>").append(esc(item)).append("</li>");
                    sb.append("</ol>");
                }
            }
            case TABLE -> {
                if (blk.getTableRows() != null && !blk.getTableRows().isEmpty()) {
                    sb.append("<table>");
                    boolean first = true;
                    for (List<String> row : blk.getTableRows()) {
                        sb.append("<tr>");
                        for (String cell : row) {
                            if (first) sb.append("<th>").append(esc(cell)).append("</th>");
                            else       sb.append("<td>").append(esc(cell)).append("</td>");
                        }
                        sb.append("</tr>");
                        first = false;
                    }
                    sb.append("</table>");
                }
            }
            default -> { if (notBlank(c)) sb.append("<p>").append(esc(c)).append("</p>"); }
        }
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private String esc(String s) { return escapeHtml(s); }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("\n", "<br/>");
    }

    private String extension(Path p) {
        String name = p.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : "FILE";
    }

    private String formatSize(long bytes) {
        if (bytes < 1024)        return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private String rootCause(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null) cause = cause.getCause();
        String msg = cause.getMessage();
        return msg != null ? msg : cause.getClass().getSimpleName();
    }

    // ── Static factory ────────────────────────────────────────────────────────

    /** Open the preview dialog for a file. Non-blocking — dialog is modal but
     *  parsing happens on a background thread so the UI stays responsive. */
    public static void show(Component parent, Path filePath) {
        Window owner = parent instanceof Window w ? w
                     : SwingUtilities.getWindowAncestor(parent);
        SwingUtilities.invokeLater(() -> {
            FilePreviewDialog dlg = new FilePreviewDialog(owner, filePath);
            dlg.setVisible(true);
        });
    }
}
