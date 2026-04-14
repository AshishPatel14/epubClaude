package com.ebookconverter.ui;

import com.ebookconverter.config.AppConfig;
import com.ebookconverter.service.queue.ConversionQueueManager;
import com.ebookconverter.ui.panel.*;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Main application window with enterprise dark sidebar navigation.
 */
public class MainFrame extends JFrame {

    private static final Logger log = LoggerFactory.getLogger(MainFrame.class);

    public static final String CARD_DASHBOARD = "dashboard";
    public static final String CARD_SINGLE    = "single";
    public static final String CARD_BATCH     = "batch";
    public static final String CARD_QUEUE     = "queue";
    public static final String CARD_WATCHER   = "watcher";
    public static final String CARD_HISTORY   = "history";
    public static final String CARD_SETTINGS  = "settings";
    public static final String CARD_LOGS      = "logs";

    private final AppConfig config;
    private final ConversionQueueManager queueManager;

    private CardLayout cardLayout;
    private JPanel contentPanel;
    private StatusBar statusBar;

    private DashboardPanel dashboardPanel;
    private SingleConversionPanel singleConversionPanel;
    private BatchConversionPanel batchConversionPanel;
    private QueueManagerPanel queueManagerPanel;
    private FolderWatcherPanel folderWatcherPanel;
    private JobHistoryPanel jobHistoryPanel;
    private SettingsPanel settingsPanel;
    private LogViewerPanel logViewerPanel;

    /** All nav buttons — used to manage active state */
    private final List<NavButton> navButtons = new ArrayList<>();

    /** Main split — field so we can set divider after pack() */
    private JSplitPane mainSplit;

    public MainFrame(AppConfig config, ConversionQueueManager queueManager) {
        this.config = config;
        this.queueManager = queueManager;
        initLookAndFeel();
        initComponents();
        initLayout();
        initWindowListeners();
    }

    private void initLookAndFeel() {
        try {
            if (config.isDarkMode()) FlatDarkLaf.setup();
            else                     FlatLightLaf.setup();
        } catch (Exception e) {
            log.warn("Could not set look and feel: {}", e.getMessage());
        }
    }

    private void initComponents() {
        dashboardPanel        = new DashboardPanel(this, queueManager);
        singleConversionPanel = new SingleConversionPanel(this, queueManager);
        batchConversionPanel  = new BatchConversionPanel(this, queueManager);
        queueManagerPanel     = new QueueManagerPanel(this, queueManager);
        folderWatcherPanel    = new FolderWatcherPanel(this, queueManager);
        jobHistoryPanel       = new JobHistoryPanel(this, queueManager);
        settingsPanel         = new SettingsPanel(this, config);
        logViewerPanel        = new LogViewerPanel(this);
        statusBar             = new StatusBar();
    }

    private void initLayout() {
        setTitle("Universal eBook Conversion Suite");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1200, 720));
        setPreferredSize(new Dimension(1440, 900));

        setJMenuBar(new MainMenuBar(this));

        cardLayout   = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.add(dashboardPanel,        CARD_DASHBOARD);
        contentPanel.add(singleConversionPanel, CARD_SINGLE);
        contentPanel.add(batchConversionPanel,  CARD_BATCH);
        contentPanel.add(queueManagerPanel,     CARD_QUEUE);
        contentPanel.add(folderWatcherPanel,    CARD_WATCHER);
        contentPanel.add(jobHistoryPanel,       CARD_HISTORY);
        contentPanel.add(settingsPanel,         CARD_SETTINGS);
        contentPanel.add(logViewerPanel,        CARD_LOGS);

        contentPanel.setMinimumSize(new Dimension(400, 0));

        JPanel sidebar = buildSidebar();
        sidebar.setMinimumSize(new Dimension(160, 0));   // can't collapse below 160
        sidebar.setMaximumSize(new Dimension(400, Integer.MAX_VALUE)); // can't grow past 400

        mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sidebar, contentPanel);
        mainSplit.setDividerSize(5);
        mainSplit.setBorder(null);
        mainSplit.setEnabled(true);            // draggable splitter
        mainSplit.setResizeWeight(0.0);        // resize affects content, not sidebar
        mainSplit.setContinuousLayout(true);   // live repaint while dragging

        // Style the divider as a slim visible handle
        mainSplit.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI() {
            @Override
            public javax.swing.plaf.basic.BasicSplitPaneDivider createDefaultDivider() {
                return new javax.swing.plaf.basic.BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g;
                        // Fill same dark colour as sidebar
                        g2.setColor(UIConstants.SIDEBAR_BG);
                        g2.fillRect(0, 0, getWidth(), getHeight());
                        // Draw a subtle 1px highlight line on the right edge
                        g2.setColor(new Color(59, 130, 246, 80));
                        g2.fillRect(getWidth() - 1, 0, 1, getHeight());
                        // Grip dots in centre
                        int cx = getWidth() / 2;
                        int cy = getHeight() / 2;
                        g2.setColor(new Color(100, 116, 139, 160));
                        for (int i = -18; i <= 18; i += 6) {
                            g2.fillOval(cx - 1, cy + i - 1, 3, 3);
                        }
                    }
                    @Override
                    public int getDividerSize() { return 5; }
                };
            }
        });

        setLayout(new BorderLayout());
        add(mainSplit,  BorderLayout.CENTER);
        add(statusBar,  BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);

        // setDividerLocation MUST be called after pack() — before that the
        // split pane has no size and silently ignores the pixel value.
        SwingUtilities.invokeLater(() -> {
            mainSplit.setDividerLocation(UIConstants.SIDEBAR_W);
            mainSplit.revalidate();
        });

        showCard(CARD_DASHBOARD);
    }

    // ─── Sidebar ─────────────────────────────────────────────────────────────

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(UIConstants.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(UIConstants.SIDEBAR_W, 0));
        sidebar.setMinimumSize(new Dimension(UIConstants.SIDEBAR_W, 0));

        sidebar.add(buildBrandArea());
        sidebar.add(buildDivider());

        // ── MAIN NAVIGATION ──
        NavButton dash = addNav(sidebar, "DB", UIConstants.CLR_BLUE,    "Dashboard",     CARD_DASHBOARD);
        addSectionLabel(sidebar, "CONVERT");
        addNav(sidebar, "SC", UIConstants.CLR_INDIGO,  "Single File",     CARD_SINGLE);
        addNav(sidebar, "BC", UIConstants.CLR_PURPLE,  "Batch Convert",   CARD_BATCH);
        addNav(sidebar, "QM", UIConstants.CLR_TEAL,    "Queue Manager",   CARD_QUEUE);
        addNav(sidebar, "FW", UIConstants.CLR_ROSE,    "Folder Watcher",  CARD_WATCHER);
        addSectionLabel(sidebar, "REPORTS");
        addNav(sidebar, "JH", UIConstants.CLR_AMBER,   "Job History",     CARD_HISTORY);
        addSectionLabel(sidebar, "SYSTEM");
        addNav(sidebar, "CF", UIConstants.CLR_SLATE,   "Settings",        CARD_SETTINGS);
        addNav(sidebar, "LG", new Color(55, 65, 81),   "Log Viewer",      CARD_LOGS);

        sidebar.add(Box.createVerticalGlue());
        sidebar.add(buildSidebarFooter());

        // Activate dashboard by default
        dash.setActive(true);
        return sidebar;
    }

    private JPanel buildBrandArea() {
        JPanel brand = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Logo badge
                g2.setColor(UIConstants.SIDEBAR_ACCENT);
                g2.fillRoundRect(20, 14, 34, 34, 10, 10);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 16));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString("E", 20 + (34 - fm.stringWidth("E")) / 2,
                        14 + (34 - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        brand.setBackground(UIConstants.SIDEBAR_BG);
        brand.setPreferredSize(new Dimension(UIConstants.SIDEBAR_W, 66));
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        brand.setBorder(BorderFactory.createEmptyBorder(0, 66, 0, 16));

        JPanel text = new JPanel(new BorderLayout(0, 1));
        text.setOpaque(false);

        JLabel name = new JLabel("eBook Suite");
        name.setFont(new Font("Segoe UI", Font.BOLD, 14));
        name.setForeground(Color.WHITE);

        JLabel edition = new JLabel("ENTERPRISE EDITION");
        edition.setFont(new Font("Segoe UI", Font.BOLD, 9));
        edition.setForeground(UIConstants.SIDEBAR_ACCENT);

        text.add(name,    BorderLayout.CENTER);
        text.add(edition, BorderLayout.SOUTH);
        brand.add(text, BorderLayout.CENTER);
        return brand;
    }

    private JPanel buildDivider() {
        JPanel d = new JPanel();
        d.setBackground(UIConstants.SIDEBAR_DIV);
        d.setPreferredSize(new Dimension(UIConstants.SIDEBAR_W, 1));
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return d;
    }

    private void addSectionLabel(JPanel sidebar, String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(UIConstants.FONT_NAV_SECT);
        lbl.setForeground(UIConstants.SIDEBAR_MUTED);
        lbl.setBorder(BorderFactory.createEmptyBorder(14, 20, 4, 20));
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(lbl);
    }

    private NavButton addNav(JPanel sidebar, String icon, Color color, String label, String card) {
        NavButton btn = new NavButton(icon, color, label, card);
        navButtons.add(btn);
        sidebar.add(btn);
        return btn;
    }

    private JPanel buildSidebarFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(new Color(8, 14, 26));
        footer.setPreferredSize(new Dimension(UIConstants.SIDEBAR_W, 44));
        footer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        footer.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));

        JLabel ver = new JLabel("v1.0.0  |  Java " + System.getProperty("java.version").split("\\.")[0]);
        ver.setFont(UIConstants.FONT_SMALL);
        ver.setForeground(UIConstants.SIDEBAR_MUTED);
        footer.add(ver, BorderLayout.CENTER);
        return footer;
    }

    // ─── NavButton (custom-painted sidebar item) ──────────────────────────────

    private class NavButton extends JPanel {
        private final String icon;
        private final Color  iconColor;
        private final String label;
        boolean active;
        boolean hovered;

        NavButton(String icon, Color iconColor, String label, String card) {
            this.icon      = icon;
            this.iconColor = iconColor;
            this.label     = label;
            setOpaque(false);
            setPreferredSize(new Dimension(UIConstants.SIDEBAR_W, UIConstants.NAV_ITEM_H));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, UIConstants.NAV_ITEM_H));
            setAlignmentX(LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited (java.awt.event.MouseEvent e) { hovered = false; repaint(); }
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    navButtons.forEach(b -> b.setActive(false));
                    setActive(true);
                    showCard(card);
                }
            });
        }

        void setActive(boolean a) { active = a; repaint(); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,     RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();

            if (active) {
                g2.setColor(UIConstants.SIDEBAR_ACTIVE);
                g2.fillRect(0, 0, w, h);
                g2.setColor(UIConstants.SIDEBAR_ACCENT);
                g2.fillRect(0, 0, 3, h);
            } else if (hovered) {
                g2.setColor(UIConstants.SIDEBAR_HOVER);
                g2.fillRect(0, 0, w, h);
            }

            // Icon badge
            int bx = 16, by = (h - 26) / 2, bs = 26;
            Color ic = active ? UIConstants.SIDEBAR_ACCENT : iconColor;
            g2.setColor(new Color(ic.getRed(), ic.getGreen(), ic.getBlue(),
                    active ? 220 : 170));
            g2.fillRoundRect(bx, by, bs, bs, 6, 6);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(icon,
                    bx + (bs - fm.stringWidth(icon)) / 2,
                    by + (bs - fm.getHeight()) / 2 + fm.getAscent());

            // Label text — clip to right edge so it never overflows
            g2.setFont(active ? UIConstants.FONT_NAV_BOLD : UIConstants.FONT_NAV);
            g2.setColor(active ? Color.WHITE : UIConstants.SIDEBAR_TEXT);
            fm = g2.getFontMetrics();
            int textX  = bx + bs + 12;
            int textY  = h / 2 + fm.getAscent() / 2 - 1;
            int maxTW  = w - textX - 12;          // 12px right margin
            String lbl = label;
            // Truncate with ellipsis only if truly needed
            if (fm.stringWidth(lbl) > maxTW && maxTW > 0) {
                while (lbl.length() > 1 && fm.stringWidth(lbl + "\u2026") > maxTW)
                    lbl = lbl.substring(0, lbl.length() - 1);
                lbl = lbl + "\u2026";
            }
            g2.drawString(lbl, textX, textY);

            g2.dispose();
        }
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    public void showCard(String name) {
        cardLayout.show(contentPanel, name);
    }

    public StatusBar getStatusBar() { return statusBar; }

    public void setStatus(String message) { statusBar.setMessage(message); }

    public void toggleTheme() {
        boolean isDark = config.isDarkMode();
        config.setDarkMode(!isDark);
        try {
            if (!isDark) FlatDarkLaf.setup();
            else         FlatLightLaf.setup();
            SwingUtilities.updateComponentTreeUI(this);
        } catch (Exception e) {
            log.warn("Theme toggle failed: {}", e.getMessage());
        }
    }

    private void initWindowListeners() {
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { confirmAndExit(); }
        });
    }

    private void confirmAndExit() {
        int active = queueManager.getActiveJobs().size();
        if (active > 0) {
            int choice = JOptionPane.showConfirmDialog(this,
                    active + " conversion job(s) are still running.\nExit anyway?",
                    "Confirm Exit", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) return;
        }
        log.info("Application exit requested");
        queueManager.shutdown();
        dispose();
        System.exit(0);
    }
}
