package com.ebookconverter.ui.panel;

import com.ebookconverter.config.AppConfig;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;

import javax.swing.*;
import java.awt.*;

/**
 * Application settings panel with tabbed cards — General, Conversion, Tools, Performance.
 */
public class SettingsPanel extends JPanel {

    private final MainFrame mainFrame;
    private final AppConfig config;

    private JSpinner  threadCountSpinner;
    private JCheckBox darkModeCheck;
    private JCheckBox autoRepairCheck;
    private JCheckBox autoValidateCheck;
    private JCheckBox resumeOnStartupCheck;
    private JSpinner  historyRetentionSpinner;
    private JTextField tempDirField;
    private JTextField calibrePathField;
    private JTextField tesseractPathField;
    private JSpinner  maxFileSizeSpinner;

    public SettingsPanel(MainFrame mainFrame, AppConfig config) {
        this.mainFrame = mainFrame;
        this.config    = config;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
    }

    private void buildUI() {
        add(UIConstants.panelHeader("Settings",
                "Application preferences, tools, and performance tuning"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 0));
        content.setBackground(UIConstants.CONTENT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(20, 24, 0, 24));

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UIConstants.FONT_BODY);
        tabs.setBackground(UIConstants.CONTENT_BG);
        tabs.addTab("  General  ",     buildGeneralTab());
        tabs.addTab("  Conversion  ",  buildConversionTab());
        tabs.addTab("  External Tools  ", buildExternalToolsTab());
        tabs.addTab("  Performance  ", buildPerformanceTab());
        content.add(tabs, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);
        add(buildButtonBar(), BorderLayout.SOUTH);
    }

    // ─── Tabs ─────────────────────────────────────────────────────────────────

    private JPanel buildGeneralTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UIConstants.CARD_BG);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        GridBagConstraints g = gbc();

        row(panel, g, 0, "UI Theme",
            darkModeCheck = check("Enable dark mode", config.isDarkMode()));
        darkModeCheck.addActionListener(e -> mainFrame.toggleTheme());

        row(panel, g, 1, "Resume pending jobs on startup",
            resumeOnStartupCheck = check("", config.isResumeOnStartup()));

        row(panel, g, 2, "Job history retention (days)",
            historyRetentionSpinner = spinner(90, 1, 3650));

        // Temp directory with browse
        g.gridy = 3; g.gridx = 0; g.weightx = 0;
        panel.add(fieldLabel("Temp directory"), g);
        g.gridx = 1; g.weightx = 1;
        tempDirField = UIConstants.styledField("Temporary working directory");
        tempDirField.setText(config.getTempDirectory());
        panel.add(tempDirField, g);
        g.gridx = 2; g.weightx = 0;
        JButton browseTemp = UIConstants.outlineButton("Browse...");
        browseTemp.addActionListener(e -> {
            JFileChooser ch = new JFileChooser();
            ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                tempDirField.setText(ch.getSelectedFile().getAbsolutePath());
        });
        panel.add(browseTemp, g);

        spacer(panel, g, 4);
        return panel;
    }

    private JPanel buildConversionTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UIConstants.CARD_BG);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        GridBagConstraints g = gbc();

        row(panel, g, 0, "Auto-repair corrupt files",
            autoRepairCheck = check("", config.isAutoRepair()));

        row(panel, g, 1, "Validate files before conversion",
            autoValidateCheck = check("", config.isAutoValidate()));

        row(panel, g, 2, "Max in-memory file size (MB)",
            maxFileSizeSpinner = spinner(512, 64, 8192));

        spacer(panel, g, 3);
        return panel;
    }

    private JPanel buildExternalToolsTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UIConstants.CARD_BG);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        GridBagConstraints g = gbc();

        g.gridy = 0; g.gridx = 0; g.weightx = 0;
        panel.add(fieldLabel("Calibre ebook-convert"), g);
        g.gridx = 1; g.weightx = 1;
        calibrePathField = UIConstants.styledField("Path to ebook-convert executable");
        calibrePathField.setText(config.getCalibrePath());
        panel.add(calibrePathField, g);
        g.gridx = 2; g.weightx = 0;
        JButton bc = UIConstants.outlineButton("Browse...");
        bc.addActionListener(e -> browseExe(calibrePathField));
        panel.add(bc, g);

        g.gridy = 1; g.gridx = 0;
        panel.add(fieldLabel("Tesseract OCR path"), g);
        g.gridx = 1; g.weightx = 1;
        tesseractPathField = UIConstants.styledField("Path to tesseract executable");
        tesseractPathField.setText(config.getTesseractPath());
        panel.add(tesseractPathField, g);
        g.gridx = 2; g.weightx = 0;
        JButton bt = UIConstants.outlineButton("Browse...");
        bt.addActionListener(e -> browseExe(tesseractPathField));
        panel.add(bt, g);

        // Info note
        g.gridy = 2; g.gridx = 0; g.gridwidth = 3; g.weightx = 1;
        JLabel note = new JLabel("Leave blank to use executables found on the system PATH.");
        note.setFont(UIConstants.FONT_SMALL);
        note.setForeground(UIConstants.TEXT_MUTED);
        note.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        panel.add(note, g);

        g.gridy = 3; g.gridwidth = 3; spacer(panel, g, 3);
        return panel;
    }

    private JPanel buildPerformanceTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UIConstants.CARD_BG);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        GridBagConstraints g = gbc();

        int cores = Runtime.getRuntime().availableProcessors();
        row(panel, g, 0, "Concurrent conversion threads",
            threadCountSpinner = spinner(config.getThreadCount(), 1, cores * 2));

        g.gridy = 1; g.gridx = 0; g.gridwidth = 3; g.weightx = 1;
        JLabel coresInfo = new JLabel("Available CPU cores: " + cores
                + "   |   JVM max heap: " + (Runtime.getRuntime().maxMemory() / (1024 * 1024)) + " MB");
        coresInfo.setFont(UIConstants.FONT_SMALL);
        coresInfo.setForeground(UIConstants.TEXT_SECONDARY);
        panel.add(coresInfo, g);

        g.gridy = 2; spacer(panel, g, 2);
        return panel;
    }

    // ─── Bottom save bar ──────────────────────────────────────────────────────

    private JPanel buildButtonBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        bar.setBackground(UIConstants.CONTENT_BG);
        bar.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, UIConstants.CARD_BORDER));

        JButton resetBtn = UIConstants.outlineButton("Reset to Defaults");
        resetBtn.addActionListener(e -> {
            config.resetToDefaults();
            JOptionPane.showMessageDialog(this, "Settings reset. Restart may be required.",
                    "Reset", JOptionPane.INFORMATION_MESSAGE);
        });

        JButton saveBtn = UIConstants.primaryButton("Save Settings");
        saveBtn.addActionListener(e -> saveSettings());

        bar.add(resetBtn);
        bar.add(saveBtn);
        return bar;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private GridBagConstraints gbc() {
        GridBagConstraints g = new GridBagConstraints();
        g.fill   = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;
        g.insets = new Insets(7, 4, 7, 8);
        return g;
    }

    private void row(JPanel panel, GridBagConstraints g, int row, String label, JComponent ctrl) {
        g.gridy = row; g.gridx = 0; g.weightx = 0; g.gridwidth = 1;
        panel.add(fieldLabel(label), g);
        g.gridx = 1; g.weightx = 1;
        panel.add(ctrl, g);
    }

    private void spacer(JPanel panel, GridBagConstraints g, int row) {
        g.gridy = row; g.gridx = 0; g.gridwidth = 3; g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        panel.add(Box.createVerticalGlue(), g);
    }

    private JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UIConstants.FONT_BODY);
        l.setForeground(UIConstants.TEXT_SECONDARY);
        l.setPreferredSize(new Dimension(260, 0));
        return l;
    }

    private JCheckBox check(String text, boolean sel) {
        JCheckBox cb = new JCheckBox(text, sel);
        cb.setFont(UIConstants.FONT_BODY);
        cb.setForeground(UIConstants.TEXT_PRIMARY);
        cb.setBackground(UIConstants.CARD_BG);
        return cb;
    }

    private JSpinner spinner(int val, int min, int max) {
        JSpinner s = new JSpinner(new SpinnerNumberModel(val, min, max, 1));
        s.setFont(UIConstants.FONT_BODY);
        s.setPreferredSize(new Dimension(100, 30));
        return s;
    }

    private void browseExe(JTextField field) {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Select Executable");
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
            field.setText(ch.getSelectedFile().getAbsolutePath());
    }

    // ─── Save ─────────────────────────────────────────────────────────────────

    private void saveSettings() {
        config.setDarkMode(darkModeCheck.isSelected());
        config.setAutoRepair(autoRepairCheck.isSelected());
        config.setAutoValidate(autoValidateCheck.isSelected());
        config.setResumeOnStartup(resumeOnStartupCheck.isSelected());
        config.setTempDirectory(tempDirField.getText().trim());
        config.setCalibrePath(calibrePathField.getText().trim());
        config.setTesseractPath(tesseractPathField.getText().trim());
        config.setThreadCount((Integer) threadCountSpinner.getValue());
        config.save();
        JOptionPane.showMessageDialog(this, "Settings saved successfully.",
                "Settings Saved", JOptionPane.INFORMATION_MESSAGE);
        mainFrame.setStatus("Settings saved");
    }
}
