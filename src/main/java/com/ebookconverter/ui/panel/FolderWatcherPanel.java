package com.ebookconverter.ui.panel;

import com.ebookconverter.model.enums.OutputFormat;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.service.watchfolder.FolderWatcherService;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Folder watcher panel — configure a hot-folder and auto-convert new files.
 */
public class FolderWatcherPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;
    private final FolderWatcherService watcherService;

    private JTextField watchDirField;
    private JTextField outputDirField;
    private JComboBox<OutputFormat> formatCombo;
    private JTextArea logArea;
    private JButton startBtn;
    private JButton stopBtn;
    private JLabel statusBadge;

    public FolderWatcherPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame      = mainFrame;
        this.queueManager   = queueManager;
        this.watcherService = new FolderWatcherService(queueManager);
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Folder Watcher",
                "Automatically convert files placed in a watched directory"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(16, 0));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        content.add(buildConfigCard(), BorderLayout.WEST);
        content.add(buildLogCard(),    BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);
    }

    private JPanel buildConfigCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));
        card.setPreferredSize(new Dimension(320, 0));

        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL; g.gridwidth = 2;
        g.insets = new Insets(5, 2, 5, 2); g.weightx = 1;

        g.gridy = 0;
        JLabel title = new JLabel("Watch Configuration");
        title.setFont(UIConstants.FONT_SUBHEADING);
        title.setForeground(UIConstants.TEXT_PRIMARY);
        title.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        card.add(title, g);

        g.gridy = 1; card.add(fieldLabel("Watch Folder"), g);
        g.gridy = 2;
        watchDirField = UIConstants.styledField("Folder to monitor for new files");
        card.add(watchDirField, g);
        g.gridy = 3;
        JButton browseWatch = UIConstants.outlineButton("Browse Watch Folder...");
        browseWatch.addActionListener(e -> browseDir(watchDirField));
        card.add(browseWatch, g);

        g.gridy = 4; card.add(fieldLabel("Output Folder"), g);
        g.gridy = 5;
        outputDirField = UIConstants.styledField("Where to save converted files");
        card.add(outputDirField, g);
        g.gridy = 6;
        JButton browseOut = UIConstants.outlineButton("Browse Output Folder...");
        browseOut.addActionListener(e -> browseDir(outputDirField));
        card.add(browseOut, g);

        g.gridy = 7; card.add(fieldLabel("Convert to Format"), g);
        g.gridy = 8;
        formatCombo = new JComboBox<>(OutputFormat.values());
        formatCombo.setFont(UIConstants.FONT_BODY);
        formatCombo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> l, Object v, int i, boolean sel, boolean foc) {
                super.getListCellRendererComponent(l, v, i, sel, foc);
                if (v instanceof OutputFormat f) setText(f.getDisplayName());
                return this;
            }
        });
        card.add(formatCombo, g);

        g.gridy = 9;
        card.add(Box.createVerticalStrut(6), g);

        // Status badge
        g.gridy = 10;
        statusBadge = new JLabel("  INACTIVE  ");
        statusBadge.setFont(UIConstants.FONT_SMALL);
        statusBadge.setOpaque(true);
        statusBadge.setBackground(UIConstants.BADGE_GREY_BG);
        statusBadge.setForeground(UIConstants.BADGE_GREY_FG);
        statusBadge.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        card.add(statusBadge, g);

        g.gridy = 11;
        card.add(Box.createVerticalStrut(8), g);

        // Start / Stop buttons
        g.gridy = 12;
        JPanel btnRow = new JPanel(new GridLayout(1, 2, 8, 0));
        btnRow.setOpaque(false);
        startBtn = UIConstants.successButton("Start Watching");
        stopBtn  = UIConstants.dangerButton("Stop");
        stopBtn.setEnabled(false);
        startBtn.addActionListener(e -> startWatching());
        stopBtn.addActionListener(e -> stopWatching());
        btnRow.add(startBtn);
        btnRow.add(stopBtn);
        card.add(btnRow, g);

        // Spacer
        g.gridy = 13; g.weighty = 1; g.fill = GridBagConstraints.BOTH;
        card.add(Box.createVerticalGlue(), g);
        return card;
    }

    private JPanel buildLogCard() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        hdr.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        JLabel title = new JLabel("Activity Log");
        title.setFont(UIConstants.FONT_SUBHEADING);
        title.setForeground(UIConstants.TEXT_PRIMARY);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        JButton clearBtn = UIConstants.outlineButton("Clear");
        clearBtn.addActionListener(e -> logArea.setText(""));
        hdr.add(title, BorderLayout.WEST);
        hdr.add(clearBtn, BorderLayout.EAST);
        card.add(hdr, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(UIConstants.FONT_MONO);
        logArea.setBackground(new Color(15, 23, 42));
        logArea.setForeground(new Color(203, 213, 225));
        logArea.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JScrollPane sp = new JScrollPane(logArea);
        sp.setBorder(BorderFactory.createLineBorder(new Color(30, 42, 64), 1));
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UIConstants.FONT_SMALL);
        l.setForeground(UIConstants.TEXT_SECONDARY);
        return l;
    }

    private void browseDir(JTextField field) {
        JFileChooser ch = new JFileChooser();
        ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            field.setText(ch.getSelectedFile().getAbsolutePath());
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    private void startWatching() {
        String watch = watchDirField.getText().trim();
        String out   = outputDirField.getText().trim();
        if (watch.isEmpty() || out.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select both watch and output folders.",
                    "Missing Folders", JOptionPane.WARNING_MESSAGE);
            return;
        }

        OutputFormat fmt = (OutputFormat) formatCombo.getSelectedItem();
        watcherService.setOnFileDetected(path -> {
            String msg = java.time.LocalTime.now().toString().substring(0, 8)
                    + "  Detected: " + path.getFileName();
            SwingUtilities.invokeLater(() -> appendLog(msg));
        });

        try {
            watcherService.startWatching(Path.of(watch), Path.of(out), fmt);
            startBtn.setEnabled(false);
            stopBtn.setEnabled(true);
            statusBadge.setText("  WATCHING  ");
            statusBadge.setBackground(UIConstants.BADGE_OK_BG);
            statusBadge.setForeground(UIConstants.BADGE_OK_FG);
            appendLog("Watcher started: " + watch);
            mainFrame.setStatus("Folder watcher active: " + watch);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Failed to start watcher: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopWatching() {
        watcherService.stopWatching();
        startBtn.setEnabled(true);
        stopBtn.setEnabled(false);
        statusBadge.setText("  INACTIVE  ");
        statusBadge.setBackground(UIConstants.BADGE_GREY_BG);
        statusBadge.setForeground(UIConstants.BADGE_GREY_FG);
        appendLog("Watcher stopped.");
        mainFrame.setStatus("Folder watcher stopped");
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            String ts = java.time.LocalTime.now().toString().substring(0, 8);
            logArea.append("[" + ts + "] " + msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
}
