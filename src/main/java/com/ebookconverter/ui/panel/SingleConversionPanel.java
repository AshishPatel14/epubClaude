package com.ebookconverter.ui.panel;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.model.enums.OutputFormat;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;
import com.ebookconverter.ui.dialog.FilePreviewDialog;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * Single-file conversion panel with drag-drop zone, settings card, and live log.
 */
public class SingleConversionPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;

    private JTextField inputFileField;
    private JTextField outputDirField;
    private JComboBox<OutputFormat> outputFormatCombo;
    private JCheckBox validateCheck;
    private JCheckBox repairCheck;
    private JCheckBox ocrCheck;
    private JProgressBar progressBar;
    private JLabel statusLabel;
    private JButton convertButton;
    private JButton previewButton;
    private JTextArea logArea;

    public SingleConversionPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame    = mainFrame;
        this.queueManager = queueManager;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
        setupDragDrop();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Single File Conversion",
                "Convert one file — drag and drop or browse to select"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 16));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        JPanel formCard = buildFormCard();
        JPanel logCard  = buildLogCard();
        formCard.setMinimumSize(new Dimension(0, 270));
        logCard.setMinimumSize(new Dimension(0, 120));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, formCard, logCard);
        split.setDividerLocation(320);
        split.setResizeWeight(0.45);
        split.setBorder(null);
        split.setDividerSize(6);
        split.setBackground(UIConstants.CONTENT_BG);

        content.add(split, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);
    }

    private JPanel buildFormCard() {
        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(20, 24, 20, 24)
        ));

        // Section title
        JLabel title = new JLabel("Conversion Settings");
        title.setFont(UIConstants.FONT_SUBHEADING);
        title.setForeground(UIConstants.TEXT_PRIMARY);
        title.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        card.add(title, BorderLayout.NORTH);

        // Form grid
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets  = new Insets(7, 4, 7, 8);
        gbc.fill    = GridBagConstraints.HORIZONTAL;
        gbc.anchor  = GridBagConstraints.WEST;

        // Input file
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        form.add(fieldLabel("Input File"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        inputFileField = UIConstants.styledField("Drag-and-drop a file, or click Browse");
        inputFileField.setEditable(false);
        form.add(inputFileField, gbc);
        gbc.gridx = 2; gbc.weightx = 0;
        JButton browseIn = UIConstants.outlineButton("Browse...");
        browseIn.addActionListener(e -> browseInputFile());
        form.add(browseIn, gbc);

        gbc.gridx = 3; gbc.weightx = 0;
        previewButton = UIConstants.outlineButton("Preview");
        previewButton.setEnabled(false);
        previewButton.setToolTipText("Preview the selected source file");
        previewButton.addActionListener(e -> openPreview());
        form.add(previewButton, gbc);

        // Output directory
        gbc.gridx = 0; gbc.gridy = 1;
        form.add(fieldLabel("Output Directory"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        outputDirField = UIConstants.styledField("Destination folder for converted files");
        form.add(outputDirField, gbc);
        gbc.gridx = 2; gbc.weightx = 0;
        JButton browseOut = UIConstants.outlineButton("Browse...");
        browseOut.addActionListener(e -> browseOutputDir());
        form.add(browseOut, gbc);

        // Output format
        gbc.gridx = 0; gbc.gridy = 2;
        form.add(fieldLabel("Output Format"), gbc);
        gbc.gridx = 1; gbc.weightx = 1;
        outputFormatCombo = new JComboBox<>(OutputFormat.values());
        outputFormatCombo.setFont(UIConstants.FONT_BODY);
        outputFormatCombo.setRenderer(formatRenderer());
        form.add(outputFormatCombo, gbc);

        // Options row
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 3;
        JPanel opts = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 0));
        opts.setOpaque(false);
        validateCheck = styledCheck("Validate",        true);
        repairCheck   = styledCheck("Auto-Repair",     true);
        ocrCheck      = styledCheck("Run OCR (scanned PDFs)", false);
        opts.add(validateCheck);
        opts.add(repairCheck);
        opts.add(ocrCheck);
        form.add(opts, gbc);

        card.add(form, BorderLayout.CENTER);

        // Bottom: progress + status + buttons
        card.add(buildProgressAndButtons(), BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildProgressAndButtons() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);

        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Ready");
        progressBar.setForeground(UIConstants.CLR_BLUE);
        progressBar.setFont(UIConstants.FONT_SMALL);
        progressBar.setPreferredSize(new Dimension(0, 16));
        p.add(progressBar, BorderLayout.NORTH);

        statusLabel = new JLabel(" ");
        statusLabel.setFont(UIConstants.FONT_SMALL);
        statusLabel.setForeground(UIConstants.TEXT_SECONDARY);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        JButton clearBtn = UIConstants.outlineButton("Clear");
        clearBtn.addActionListener(e -> clearForm());
        convertButton = UIConstants.primaryButton("Convert Now");
        convertButton.addActionListener(e -> submitConversion());
        btns.add(clearBtn);
        btns.add(convertButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(statusLabel, BorderLayout.WEST);
        bottom.add(btns,        BorderLayout.EAST);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildLogCard() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(BorderFactory.createCompoundBorder(
            new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC),
            BorderFactory.createEmptyBorder(16, 20, 16, 20)
        ));

        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setOpaque(false);
        hdr.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UIConstants.CARD_BORDER));
        JLabel lbl = new JLabel("Conversion Log");
        lbl.setFont(UIConstants.FONT_SUBHEADING);
        lbl.setForeground(UIConstants.TEXT_PRIMARY);
        lbl.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        JButton clearLog = UIConstants.outlineButton("Clear");
        clearLog.addActionListener(e -> logArea.setText(""));
        hdr.add(lbl, BorderLayout.WEST);
        hdr.add(clearLog, BorderLayout.EAST);
        card.add(hdr, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(UIConstants.FONT_MONO);
        logArea.setBackground(new Color(15, 23, 42));
        logArea.setForeground(new Color(203, 213, 225));
        logArea.setCaretColor(Color.WHITE);
        logArea.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JScrollPane sp = new JScrollPane(logArea);
        sp.setBorder(BorderFactory.createLineBorder(new Color(30, 42, 64), 1));
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UIConstants.FONT_BODY);
        l.setForeground(UIConstants.TEXT_SECONDARY);
        l.setPreferredSize(new Dimension(130, 0));
        return l;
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
                    JList<?> list, Object value, int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                if (value instanceof OutputFormat f) setText(f.getDisplayName());
                return this;
            }
        };
    }

    // ─── Drag-and-drop ────────────────────────────────────────────────────────

    private void setupDragDrop() {
        new DropTarget(inputFileField, DnDConstants.ACTION_COPY, new DropTargetAdapter() {
            @Override public void drop(DropTargetDropEvent dtde) {
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) dtde.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    if (!files.isEmpty()) {
                        File f = files.get(0);
                        inputFileField.setText(f.getAbsolutePath());
                        if (outputDirField.getText().isBlank())
                            outputDirField.setText(f.getParent());
                        appendLog("File loaded: " + f.getName());
                        previewButton.setEnabled(true);
                    }
                } catch (Exception e) { appendLog("Drag-drop error: " + e.getMessage()); }
            }
        });
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    private void browseInputFile() {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Select Input File");
        ch.setFileFilter(new FileNameExtensionFilter(
            "Supported Files", "epub","pdf","docx","doc","txt","html","xhtml","xml","md","rtf","odt","mobi","azw3","fb2"));
        ch.setAcceptAllFileFilterUsed(true);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = ch.getSelectedFile();
            inputFileField.setText(f.getAbsolutePath());
            if (outputDirField.getText().isBlank()) outputDirField.setText(f.getParent());
            previewButton.setEnabled(true);
        }
    }

    private void browseOutputDir() {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Select Output Directory");
        ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            outputDirField.setText(ch.getSelectedFile().getAbsolutePath());
    }

    private void submitConversion() {
        String inp = inputFileField.getText().trim();
        String out = outputDirField.getText().trim();
        if (inp.isEmpty()) { error("Please select an input file."); return; }
        if (out.isEmpty()) { error("Please select an output directory."); return; }

        OutputFormat fmt = (OutputFormat) outputFormatCombo.getSelectedItem();
        ConversionJob job = new ConversionJob(Path.of(inp), fmt, Path.of(out));
        job.setShouldValidate(validateCheck.isSelected());
        job.setShouldRepair(repairCheck.isSelected());
        job.setShouldRunOCR(ocrCheck.isSelected());

        queueManager.setOnProgressUpdate(j -> {
            if (j.getJobId().equals(job.getJobId())) SwingUtilities.invokeLater(() -> {
                progressBar.setValue(j.getProgressPercent());
                progressBar.setString(j.getCurrentStep());
                statusLabel.setText(j.getStatus().getDisplayName());
                appendLog("[" + j.getStatus() + "] " + j.getCurrentStep());
            });
        });
        queueManager.setOnJobCompleted(j -> {
            if (j.getJobId().equals(job.getJobId())) SwingUtilities.invokeLater(() -> {
                progressBar.setValue(100);
                progressBar.setString("Complete");
                statusLabel.setText(j.getStatus().getDisplayName());
                appendLog("Output: " + j.getOutputFilePath());
                convertButton.setEnabled(true);
                mainFrame.setStatus("Conversion complete: " + j.getOutputFilePath());
            });
        });
        queueManager.setOnJobFailed(j -> {
            if (j.getJobId().equals(job.getJobId())) SwingUtilities.invokeLater(() -> {
                statusLabel.setText("FAILED: " + String.join("; ", j.getErrorMessages()));
                appendLog("ERROR: " + String.join("\n", j.getErrorMessages()));
                convertButton.setEnabled(true);
                progressBar.setString("Failed");
            });
        });

        String id = queueManager.submit(job);
        convertButton.setEnabled(false);
        progressBar.setValue(0);
        progressBar.setString("Queued…");
        appendLog("Job submitted: " + id);
        mainFrame.setStatus("Queued: " + Path.of(inp).getFileName());
    }

    private void openPreview() {
        String path = inputFileField.getText().trim();
        if (path.isEmpty()) return;
        FilePreviewDialog.show(this, Path.of(path));
    }

    private void clearForm() {
        inputFileField.setText("");
        outputDirField.setText("");
        progressBar.setValue(0);
        progressBar.setString("Ready");
        statusLabel.setText(" ");
        logArea.setText("");
        convertButton.setEnabled(true);
        previewButton.setEnabled(false);
    }

    private void appendLog(String msg) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(msg + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Validation Error", JOptionPane.WARNING_MESSAGE);
    }
}
