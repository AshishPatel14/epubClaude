package com.ebookconverter.ui.panel;

import com.ebookconverter.model.ConversionJob;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.ui.MainFrame;
import com.ebookconverter.ui.UIConstants;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.util.List;

/**
 * Job history panel — searchable, filterable table with badge status and CSV export.
 */
public class JobHistoryPanel extends JPanel {

    private final MainFrame mainFrame;
    private final ConversionQueueManager queueManager;

    private DefaultTableModel tableModel;
    private JTable historyTable;
    private TableRowSorter<DefaultTableModel> sorter;
    private JTextField searchField;
    private JComboBox<String> statusFilter;
    private JLabel countLabel;

    private static final String[] COLS = {
        "File", "Input", "Output", "Status", "Created", "Completed", "Size", "Warnings"
    };

    public JobHistoryPanel(MainFrame mainFrame, ConversionQueueManager queueManager) {
        this.mainFrame    = mainFrame;
        this.queueManager = queueManager;
        setLayout(new BorderLayout());
        setBackground(UIConstants.CONTENT_BG);
        buildUI();
        loadHistory();
    }

    // ─── Build ────────────────────────────────────────────────────────────────

    private void buildUI() {
        add(UIConstants.panelHeader("Job History",
                "Completed, failed, and cancelled conversions"), BorderLayout.NORTH);

        JPanel wrapper = new JPanel(new BorderLayout(0, 0));
        wrapper.setBackground(UIConstants.CONTENT_BG);
        wrapper.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));

        wrapper.add(buildFilterBar(),  BorderLayout.NORTH);
        wrapper.add(buildTableCard(),  BorderLayout.CENTER);
        wrapper.add(buildBottomBar(),  BorderLayout.SOUTH);
        add(wrapper, BorderLayout.CENTER);
    }

    private JPanel buildFilterBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));

        JLabel searchIcon = new JLabel("Search:");
        searchIcon.setFont(UIConstants.FONT_BODY);
        searchIcon.setForeground(UIConstants.TEXT_SECONDARY);
        bar.add(searchIcon);

        searchField = new JTextField(22);
        searchField.setFont(UIConstants.FONT_BODY);
        searchField.setPreferredSize(new Dimension(220, 32));
        searchField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UIConstants.CARD_BORDER, 1),
            BorderFactory.createEmptyBorder(5, 10, 5, 10)
        ));
        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e)  { applyFilter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e)  { applyFilter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
        });
        bar.add(searchField);

        JLabel statusLbl = new JLabel("Status:");
        statusLbl.setFont(UIConstants.FONT_BODY);
        statusLbl.setForeground(UIConstants.TEXT_SECONDARY);
        bar.add(statusLbl);

        statusFilter = new JComboBox<>(new String[]{"All Statuses", "Completed", "Failed", "Cancelled"});
        statusFilter.setFont(UIConstants.FONT_BODY);
        statusFilter.setPreferredSize(new Dimension(150, 32));
        statusFilter.addActionListener(e -> applyFilter());
        bar.add(statusFilter);

        JButton refreshBtn = UIConstants.outlineButton("Refresh");
        refreshBtn.addActionListener(e -> loadHistory());
        bar.add(refreshBtn);

        return bar;
    }

    private JPanel buildTableCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(UIConstants.CARD_BG);
        card.setBorder(new UIConstants.RoundedLineBorder(UIConstants.CARD_BORDER, UIConstants.CARD_ARC));

        tableModel = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        historyTable = new JTable(tableModel);
        UIConstants.styleTable(historyTable);
        historyTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

        int[] widths = {280, 90, 90, 155, 150, 150, 80, 70};
        for (int i = 0; i < widths.length; i++)
            historyTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        historyTable.getColumnModel().getColumn(3).setCellRenderer(new StatusBadgeRenderer());
        historyTable.setAutoCreateRowSorter(true);

        sorter = new TableRowSorter<>(tableModel);
        historyTable.setRowSorter(sorter);

        JScrollPane sp = new JScrollPane(historyTable);
        sp.setBorder(null);
        sp.getViewport().setBackground(UIConstants.CARD_BG);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        countLabel = new JLabel("0 records");
        countLabel.setFont(UIConstants.FONT_SMALL);
        countLabel.setForeground(UIConstants.TEXT_SECONDARY);
        tableModel.addTableModelListener(e ->
            countLabel.setText(tableModel.getRowCount() + " records"));
        bar.add(countLabel, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);

        JButton exportBtn = UIConstants.outlineButton("Export CSV");
        exportBtn.addActionListener(e -> exportToCsv());

        JButton clearBtn = UIConstants.dangerButton("Clear History");
        clearBtn.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "Clear all displayed history?",
                    "Confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                tableModel.setRowCount(0);
        });

        btns.add(exportBtn);
        btns.add(clearBtn);
        bar.add(btns, BorderLayout.EAST);
        return bar;
    }

    // ─── Data ─────────────────────────────────────────────────────────────────

    private void loadHistory() {
        tableModel.setRowCount(0);
        List<ConversionJob> jobs = queueManager.getAllJobs();
        for (ConversionJob job : jobs) {
            if (!job.getStatus().isTerminal()) continue;
            tableModel.addRow(new Object[]{
                job.getInputFile()       != null ? job.getInputFile().getFileName().toString() : "?",
                job.getInputFormat()     != null ? job.getInputFormat().name() : "?",
                job.getOutputFormat()    != null ? job.getOutputFormat().getDisplayName() : "?",
                job.getStatus().getDisplayName(),
                job.getCreatedAt()       != null ? job.getCreatedAt().toString().substring(0, 19) : "--",
                job.getCompletedAt()     != null ? job.getCompletedAt().toString().substring(0, 19) : "--",
                job.getOutputFileSizeBytes() > 0  ? formatSize(job.getOutputFileSizeBytes()) : "--",
                String.valueOf(job.getWarningMessages().size())
            });
        }
    }

    private void applyFilter() {
        String text   = searchField.getText().trim();
        String status = (String) statusFilter.getSelectedItem();

        RowFilter<DefaultTableModel, Object> tf = text.isEmpty() ? null
                : RowFilter.regexFilter("(?i)" + text, 0);
        RowFilter<DefaultTableModel, Object> sf = "All Statuses".equals(status) ? null
                : RowFilter.regexFilter("(?i)" + status, 3);

        if (tf != null && sf != null)
            sorter.setRowFilter(RowFilter.andFilter(java.util.List.of(tf, sf)));
        else if (tf != null)
            sorter.setRowFilter(tf);
        else
            sorter.setRowFilter(sf);
    }

    private void exportToCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("job_history.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try (var w = new java.io.FileWriter(chooser.getSelectedFile())) {
            w.write(String.join(",", COLS) + "\n");
            for (int row = 0; row < tableModel.getRowCount(); row++) {
                StringBuilder sb = new StringBuilder();
                for (int col = 0; col < COLS.length; col++) {
                    if (col > 0) sb.append(",");
                    Object v = tableModel.getValueAt(row, col);
                    sb.append('"').append(v != null ? v.toString().replace("\"", "\"\"") : "").append('"');
                }
                w.write(sb + "\n");
            }
            JOptionPane.showMessageDialog(this, "Exported to: " + chooser.getSelectedFile(),
                    "Export Complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Export failed: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String formatSize(long bytes) {
        if (bytes < 1024)            return bytes + " B";
        if (bytes < 1024 * 1024)     return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024));
    }

    // ─── Badge renderer ───────────────────────────────────────────────────────

    private static class StatusBadgeRenderer extends JLabel implements TableCellRenderer {
        StatusBadgeRenderer() {
            setOpaque(true);
            setHorizontalAlignment(CENTER);
            setFont(UIConstants.FONT_SMALL);
            setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object val,
                boolean sel, boolean focus, int row, int col) {
            String s = val != null ? val.toString() : "";
            setText(s);
            if (sel) { setBackground(t.getSelectionBackground()); setForeground(t.getSelectionForeground()); return this; }
            switch (s) {
                case "Completed"               -> { setBackground(UIConstants.BADGE_OK_BG);   setForeground(UIConstants.BADGE_OK_FG); }
                case "Completed with Warnings" -> { setBackground(UIConstants.BADGE_WARN_BG); setForeground(UIConstants.BADGE_WARN_FG); }
                case "Failed"                  -> { setBackground(UIConstants.BADGE_ERR_BG);  setForeground(UIConstants.BADGE_ERR_FG); }
                default -> { setBackground(UIConstants.BADGE_GREY_BG); setForeground(UIConstants.BADGE_GREY_FG); }
            }
            return this;
        }
    }
}
