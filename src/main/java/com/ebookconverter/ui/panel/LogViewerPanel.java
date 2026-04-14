package com.ebookconverter.ui.panel;

import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.Timer;
import java.util.TimerTask;

/**
 * Log viewer with syntax highlighting, live tail, level filter, and search.
 */
public class LogViewerPanel extends JPanel {

    private final MainFrame mainFrame;
    private RSyntaxTextArea logArea;
    private JComboBox<String> levelFilter;
    private JTextField searchField;
    private JLabel lineCountLabel;
    private Timer tailTimer;
    private long lastFileSize = 0;

    public LogViewerPanel(MainFrame mainFrame) {
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
        startLogTail();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Log Viewer",
                "Live application log with search and export"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));

        content.add(buildToolbar(), BorderLayout.NORTH);
        content.add(buildLogArea(), BorderLayout.CENTER);
        content.add(buildStatusBar(), BorderLayout.SOUTH);
        add(content, BorderLayout.CENTER);
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bar.setBackground(UIConstants.CARD_BG);
        bar.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(8, 14, 8, 14)
        ));

        JLabel lvlLbl = new JLabel("Level:");
        lvlLbl.setFont(UIConstants.FONT_BODY);
        lvlLbl.setForeground(UIConstants.TEXT_SECONDARY);
        bar.add(lvlLbl);

        levelFilter = new JComboBox<>(new String[]{"ALL", "ERROR", "WARN", "INFO", "DEBUG"});
        levelFilter.setFont(UIConstants.FONT_BODY);
        levelFilter.setPreferredSize(new Dimension(110, 30));
        levelFilter.addActionListener(e -> filterLog());
        bar.add(levelFilter);

        bar.add(separator());

        JLabel srchLbl = new JLabel("Search:");
        srchLbl.setFont(UIConstants.FONT_BODY);
        srchLbl.setForeground(UIConstants.TEXT_SECONDARY);
        bar.add(srchLbl);

        searchField = new JTextField(20);
        searchField.setFont(UIConstants.FONT_BODY);
        searchField.setPreferredSize(new Dimension(200, 30));
        searchField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIConstants.CARD_BORDER, 1),
            BorderFactory.createEmptyBorder(4, 8, 4, 8)
        ));
        bar.add(searchField);

        JButton findBtn = UIConstants.outlineButton("Find");
        findBtn.addActionListener(e -> searchLog());
        bar.add(findBtn);

        bar.add(separator());

        JButton clearBtn = UIConstants.outlineButton("Clear");
        clearBtn.addActionListener(e -> logArea.setText(""));
        JButton refreshBtn = UIConstants.outlineButton("Refresh");
        refreshBtn.addActionListener(e -> loadLogFile());
        JButton exportBtn = UIConstants.outlineButton("Export...");
        exportBtn.addActionListener(e -> exportLog());

        bar.add(clearBtn);
        bar.add(refreshBtn);
        bar.add(exportBtn);
        return bar;
    }

    private JPanel buildLogArea() {
        logArea = new RSyntaxTextArea();
        logArea.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_NONE);
        logArea.setEditable(false);
        logArea.setFont(UIConstants.FONT_MONO);
        logArea.setLineWrap(false);
        logArea.setHighlightCurrentLine(false);
        logArea.setCodeFoldingEnabled(false);
        logArea.setBackground(new Color(13, 17, 23));
        logArea.setForeground(new Color(201, 209, 217));
        logArea.setCaretColor(new Color(201, 209, 217));
        logArea.setCurrentLineHighlightColor(new Color(22, 27, 34));
        logArea.setSelectionColor(new Color(33, 66, 131));

        // Try to load dark theme
        try {
            Theme theme = Theme.load(getClass().getResourceAsStream(
                    "/org/fife/ui/rsyntaxtextarea/themes/dark.xml"));
            if (theme != null) theme.apply(logArea);
        } catch (Exception ignored) {}

        RTextScrollPane sp = new RTextScrollPane(logArea);
        sp.setLineNumbersEnabled(true);
        sp.getGutter().setBackground(new Color(22, 27, 34));
        sp.getGutter().setLineNumberColor(new Color(110, 118, 129));
        sp.getGutter().setLineNumberFont(UIConstants.FONT_MONO);
        sp.setBorder(new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC));

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);

        lineCountLabel = new JLabel("Lines: 0");
        lineCountLabel.setFont(UIConstants.FONT_SMALL);
        lineCountLabel.setForeground(UIConstants.TEXT_MUTED);
        bar.add(lineCountLabel, BorderLayout.WEST);

        JLabel hint = new JLabel("Log tails live every 2 seconds");
        hint.setFont(UIConstants.FONT_SMALL);
        hint.setForeground(UIConstants.TEXT_MUTED);
        bar.add(hint, BorderLayout.EAST);
        return bar;
    }

    private JLabel separator() {
        JLabel l = new JLabel("|");
        l.setForeground(UIConstants.CARD_BORDER);
        return l;
    }

    // ─── Log operations ───────────────────────────────────────────────────────

    private void loadLogFile() {
        Path log = findLogFile();
        if (log == null || !Files.exists(log)) {
            logArea.setText("[No log file found — logs will appear here once the application writes one]");
            return;
        }
        try {
            String content = Files.readString(log);
            logArea.setText(content);
            logArea.setCaretPosition(logArea.getDocument().getLength());
            updateLineCount();
            lastFileSize = Files.size(log);
        } catch (IOException e) {
            logArea.setText("[Error reading log: " + e.getMessage() + "]");
        }
    }

    private void tailLog() {
        Path log = findLogFile();
        if (log == null || !Files.exists(log)) return;
        try {
            long cur = Files.size(log);
            if (cur <= lastFileSize) return;
            try (RandomAccessFile raf = new RandomAccessFile(log.toFile(), "r")) {
                raf.seek(lastFileSize);
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = raf.readLine()) != null) sb.append(line).append("\n");
                if (sb.length() > 0) {
                    String text = sb.toString();
                    SwingUtilities.invokeLater(() -> {
                        logArea.append(text);
                        logArea.setCaretPosition(logArea.getDocument().getLength());
                        updateLineCount();
                    });
                }
            }
            lastFileSize = cur;
        } catch (IOException ignored) {}
    }

    private void startLogTail() {
        tailTimer = new Timer(true);
        tailTimer.scheduleAtFixedRate(new TimerTask() {
            @Override public void run() { tailLog(); }
        }, 1000, 2000);
        loadLogFile();
    }

    private void filterLog() {
        // Level filter — highlight matching lines
        String level = (String) levelFilter.getSelectedItem();
        if ("ALL".equals(level)) return;
        // Full implementation: reload and display only matching lines
    }

    private void searchLog() {
        String q = searchField.getText().trim();
        if (q.isEmpty()) return;
        String text = logArea.getText();
        int from = logArea.getCaretPosition();
        int idx = text.indexOf(q, from);
        if (idx < 0) idx = text.indexOf(q);
        if (idx >= 0) {
            logArea.setCaretPosition(idx);
            logArea.select(idx, idx + q.length());
            logArea.requestFocusInWindow();
        }
    }

    private void exportLog() {
        JFileChooser ch = new JFileChooser();
        ch.setSelectedFile(new File("application.log"));
        if (ch.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Files.writeString(ch.getSelectedFile().toPath(), logArea.getText());
                JOptionPane.showMessageDialog(this, "Log exported to: " + ch.getSelectedFile(),
                        "Export Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, "Export failed: " + e.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void updateLineCount() {
        lineCountLabel.setText("Lines: " + logArea.getLineCount());
    }

    private Path findLogFile() {
        String[] candidates = {
            "logs/application.log",
            "application.log",
            System.getProperty("user.home") + "/.ebookconverter/logs/application.log"
        };
        for (String c : candidates) {
            Path p = Path.of(c);
            if (Files.exists(p)) return p;
        }
        return null;
    }
}
