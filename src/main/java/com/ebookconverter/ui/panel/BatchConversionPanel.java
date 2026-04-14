package com.ebookconverter.ui.panel;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.InputFormat;
import com.ebookconverter.model.enums.OutputFormat;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;
import com.ebookconverter.ui.dialog.FilePreviewDialog;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * Batch conversion panel — add files or whole folders, configure once, convert all.
 */
public class BatchConversionPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;

    private DefaultTableModel tableModel;
    private JTable fileTable;
    private JTextField outputDirField;
    private JComboBox<OutputFormat> outputFormatCombo;
    private JCheckBox recursiveCheck;
    private JCheckBox validateCheck;
    private JCheckBox repairCheck;
    private JLabel totalFilesLabel;
    private JProgressBar batchProgress;

    private static final String[] COLS = {"File Path", "Size", "Format", "Status"};

    public BatchConversionPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame    = mainFrame;
        this.queueManager = queueManager;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Batch Conversion",
                "Convert multiple files or entire folders in one operation"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(16, 0));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        content.add(buildSettingsCard(), BorderLayout.WEST);
        content.add(buildFileListCard(), BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);
        add(buildBottomBar(), BorderLayout.SOUTH);
    }

    private JPanel buildSettingsCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));
        card.setPreferredSize(new Dimension(280, 0));

        GridBagConstraints g = new GridBagConstraints();
        g.fill      = GridBagConstraints.HORIZONTAL;
        g.insets    = new Insets(5, 2, 5, 2);
        g.gridwidth = 2;
        g.weightx   = 1;

        // Section title
        g.gridy = 0;
        JLabel title = new JLabel("Batch Settings");
        title.setFont(UIConstants.FONT_SUBHEADING);
        title.setForeground(UIConstants.TEXT_PRIMARY);
        title.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        card.add(title, g);

        g.gridy = 1;
        card.add(fieldLabel("Output Format"), g);
        g.gridy = 2;
        outputFormatCombo = new JComboBox<>(OutputFormat.values());
        outputFormatCombo.setFont(UIConstants.FONT_BODY);
        outputFormatCombo.setRenderer(formatRenderer());
        card.add(outputFormatCombo, g);

        g.gridy = 3;
        card.add(fieldLabel("Output Directory"), g);
        g.gridy = 4;
        outputDirField = UIConstants.styledField("Destination folder");
        card.add(outputDirField, g);
        g.gridy = 5;
        JButton browseBtn = UIConstants.outlineButton("Browse...");
        browseBtn.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                outputDirField.setText(ch.getSelectedFile().getAbsolutePath());
        });
        card.add(browseBtn, g);

        g.gridy = 6;
        card.add(styledDivider(), g);
        g.gridy = 7;
        recursiveCheck = styledCheck("Include subfolders", true);
        card.add(recursiveCheck, g);
        g.gridy = 8;
        validateCheck = styledCheck("Validate files", true);
        card.add(validateCheck, g);
        g.gridy = 9;
        repairCheck = styledCheck("Auto-repair corrupt files", true);
        card.add(repairCheck, g);

        g.gridy = 10;
        card.add(styledDivider(), g);
        g.gridy = 11;
        totalFilesLabel = new JLabel("Files queued: 0");
        totalFilesLabel.setFont(UIConstants.FONT_SMALL);
        totalFilesLabel.setForeground(UIConstants.TEXT_SECONDARY);
        card.add(totalFilesLabel, g);

        g.gridy = 12;
        batchProgress = new JProgressBar(0, 100);
        batchProgress.setStringPainted(true);
        batchProgress.setString("Idle");
        batchProgress.setForeground(UIConstants.CLR_BLUE);
        batchProgress.setFont(UIConstants.FONT_SMALL);
        card.add(batchProgress, g);

        // Spacer
        g.gridy = 13; g.weighty = 1; g.fill = GridBagConstraints.BOTH;
        card.add(Box.createVerticalGlue(), g);
        return card;
    }

    private JPanel buildFileListCard() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));

        // Header
        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        hdr.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        JLabel title = new JLabel("Files to Convert");
        title.setFont(UIConstants.FONT_SUBHEADING);
        title.setForeground(UIConstants.TEXT_PRIMARY);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        hdr.add(title, BorderLayout.WEST);

        JPanel addBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        addBtns.setOpaque(false);
        JButton addFiles  = UIConstants.outlineButton("Add Files...");
        JButton addFolder = UIConstants.outlineButton("Add Folder...");
        JButton clearAll  = UIConstants.dangerButton("Clear All");
        addFiles.addActionListener(e -> addFiles());
        addFolder.addActionListener(e -> addFolder());
        clearAll.addActionListener(e -> clearFiles());
        addBtns.add(addFiles);
        addBtns.add(addFolder);
        addBtns.add(clearAll);
        hdr.add(addBtns, BorderLayout.EAST);
        card.add(hdr, BorderLayout.NORTH);

        // Table
        tableModel = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        fileTable = new JTable(tableModel);
        UIConstants.styleTable(fileTable);
        fileTable.getColumnModel().getColumn(0).setPreferredWidth(400);
        fileTable.getColumnModel().getColumn(1).setPreferredWidth(80);
        fileTable.getColumnModel().getColumn(2).setPreferredWidth(90);
        fileTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        fileTable.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);

        JPopupMenu pop = new JPopupMenu();

        JMenuItem previewItem = new JMenuItem("Preview File");
        previewItem.setFont(UIConstants.FONT_BODY);
        previewItem.addActionListener(e -> {
            int row = fileTable.getSelectedRow();
            if (row >= 0) {
                String fp = (String) tableModel.getValueAt(row, 0);
                FilePreviewDialog.show(fileTable, java.nio.file.Path.of(fp));
            }
        });
        pop.add(previewItem);
        pop.addSeparator();

        JMenuItem remove = new JMenuItem("Remove Selected");
        remove.setFont(UIConstants.FONT_BODY);
        remove.addActionListener(e -> removeSelectedRows());
        pop.add(remove);
        fileTable.setComponentPopupMenu(pop);

        JScrollPane sp = new JScrollPane(fileTable);
        sp.setBorder(BorderFactory.createLineBorder(UIConstants.CARD_BORDER, 1));
        sp.getViewport().setBackground(UIConstants.CARD_BG);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        bar.setBackground(UIConstants.CONTENT_BG);

        JButton viewQueue = UIConstants.outlineButton("View Queue");
        viewQueue.addActionListener(e -> mainFrame.showCard(MainFrame.CARD_QUEUE));

        JButton startBtn = UIConstants.primaryButton("Start Batch Conversion");
        startBtn.addActionListener(e -> startBatch());

        bar.add(viewQueue);
        bar.add(startBtn);
        return bar;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UIConstants.FONT_SMALL);
        l.setForeground(UIConstants.TEXT_SECONDARY);
        return l;
    }

    private JPanel styledDivider() {
        JPanel d = new JPanel();
        d.setBackground(UIConstants.CARD_BORDER);
        d.setPreferredSize(new Dimension(0, 1));
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return d;
    }

    private JCheckBox styledCheck(String text, boolean sel) {
        JCheckBox cb = new JCheckBox(text, sel);
        cb.setFont(UIConstants.FONT_BODY);
        cb.setForeground(UIConstants.TEXT_PRIMARY);
        cb.setOpaque(false);
        return cb;
    }

    private DefaultListCellRenderer formatRenderer() {
        return new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(
                    JList<?> l, Object v, int i, boolean sel, boolean foc) {
                super.getListCellRendererComponent(l, v, i, sel, foc);
                if (v instanceof OutputFormat f) setText(f.getDisplayName());
                return this;
            }
        };
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    private void addFiles() {
        JFileChooser ch = new JFileChooser();
        ch.setMultiSelectionEnabled(true);
        ch.setDialogTitle("Select Files");
        ch.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Supported Files", "epub","pdf","docx","doc","txt","html","md","rtf"));
        ch.setAcceptAllFileFilterUsed(true);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            for (File f : ch.getSelectedFiles()) addFileToTable(f.toPath());
    }

    private void addFolder() {
        JFileChooser ch = new JFileChooser();
        ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            scanFolder(ch.getSelectedFile().toPath());
    }

    private void scanFolder(Path folder) {
        int maxDepth = recursiveCheck.isSelected() ? Integer.MAX_VALUE : 1;
        try {
            Files.walkFileTree(folder, new SimpleFileVisitor<>() {
                @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String ext = getExtension(file);
                    if (InputFormat.fromExtension(ext) != InputFormat.UNKNOWN)
                        addFileToTable(file);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Error scanning folder: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void addFileToTable(Path file) {
        try {
            long size = Files.size(file);
            tableModel.addRow(new Object[]{
                file.toString(), formatSize(size), getExtension(file).toUpperCase(), "Pending"});
            updateCount();
        } catch (IOException e) {
            tableModel.addRow(new Object[]{file.toString(), "?", "?", "Error"});
        }
    }

    private void removeSelectedRows() {
        int[] sel = fileTable.getSelectedRows();
        for (int i = sel.length - 1; i >= 0; i--) tableModel.removeRow(sel[i]);
        updateCount();
    }

    private void clearFiles() { tableModel.setRowCount(0); updateCount(); }

    private void updateCount() {
        totalFilesLabel.setText("Files queued: " + tableModel.getRowCount());
    }

    private void startBatch() {
        if (tableModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "No files added.", "Empty Queue", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String out = outputDirField.getText().trim();
        if (out.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please select an output directory.",
                    "Missing Output", JOptionPane.WARNING_MESSAGE);
            return;
        }

        OutputFormat fmt = (OutputFormat) outputFormatCombo.getSelectedItem();
        Path outPath = Path.of(out);
        String batchId = java.util.UUID.randomUUID().toString();
        List<ConversionJob> jobs = new ArrayList<>();

        for (int row = 0; row < tableModel.getRowCount(); row++) {
            String fp = (String) tableModel.getValueAt(row, 0);
            ConversionJob job = new ConversionJob(Path.of(fp), fmt, outPath);
            job.setBatchJobId(batchId);
            job.setShouldValidate(validateCheck.isSelected());
            job.setShouldRepair(repairCheck.isSelected());
            jobs.add(job);
        }

        queueManager.submitBatch(jobs);
        mainFrame.setStatus(jobs.size() + " files submitted to queue.");
        mainFrame.showCard(MainFrame.CARD_QUEUE);
    }

    private String getExtension(Path file) {
        String n = file.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot >= 0 ? n.substring(dot + 1).toLowerCase() : "";
    }

    private String formatSize(long bytes) {
        if (bytes < 1024)         return bytes + " B";
        if (bytes < 1024 * 1024)  return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }
}
