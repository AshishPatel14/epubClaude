package com.ebookconverter.ui;

import javax.swing.*;
import java.awt.event.KeyEvent;

/**
 * Application menu bar.
 */
public class MainMenuBar extends JMenuBar {

    private final MainFrame frame;

    public MainMenuBar(MainFrame frame) {
        this.frame = frame;
        add(buildFileMenu());
        add(buildConvertMenu());
        add(buildViewMenu());
        add(buildToolsMenu());
        add(buildHelpMenu());
    }

    private JMenu buildFileMenu() {
        JMenu menu = new JMenu("File");
        menu.setMnemonic(KeyEvent.VK_F);

        JMenuItem openFile = new JMenuItem("Open File...");
        openFile.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, KeyEvent.CTRL_DOWN_MASK));
        openFile.addActionListener(e -> frame.showCard(MainFrame.CARD_SINGLE));

        JMenuItem openBatch = new JMenuItem("Open Batch...");
        openBatch.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O,
                KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK));
        openBatch.addActionListener(e -> frame.showCard(MainFrame.CARD_BATCH));

        JMenuItem exit = new JMenuItem("Exit");
        exit.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Q, KeyEvent.CTRL_DOWN_MASK));
        exit.addActionListener(e -> frame.dispatchEvent(
                new java.awt.event.WindowEvent(frame, java.awt.event.WindowEvent.WINDOW_CLOSING)));

        menu.add(openFile);
        menu.add(openBatch);
        menu.addSeparator();
        menu.add(exit);
        return menu;
    }

    private JMenu buildConvertMenu() {
        JMenu menu = new JMenu("Convert");

        JMenuItem toEpub = new JMenuItem("Convert to EPUB3...");
        toEpub.addActionListener(e -> frame.showCard(MainFrame.CARD_SINGLE));

        JMenuItem toPdf = new JMenuItem("Convert to PDF...");
        toPdf.addActionListener(e -> frame.showCard(MainFrame.CARD_SINGLE));

        JMenuItem toDocx = new JMenuItem("Convert to DOCX...");
        toDocx.addActionListener(e -> frame.showCard(MainFrame.CARD_SINGLE));

        menu.add(toEpub);
        menu.add(toPdf);
        menu.add(toDocx);
        menu.addSeparator();
        menu.add(new JMenuItem("Manage Presets..."));
        return menu;
    }

    private JMenu buildViewMenu() {
        JMenu menu = new JMenu("View");

        JMenuItem dashboard = new JMenuItem("Dashboard");
        dashboard.addActionListener(e -> frame.showCard(MainFrame.CARD_DASHBOARD));

        JMenuItem queue = new JMenuItem("Queue Manager");
        queue.addActionListener(e -> frame.showCard(MainFrame.CARD_QUEUE));

        JMenuItem history = new JMenuItem("Job History");
        history.addActionListener(e -> frame.showCard(MainFrame.CARD_HISTORY));

        JMenuItem logs = new JMenuItem("Log Viewer");
        logs.addActionListener(e -> frame.showCard(MainFrame.CARD_LOGS));

        JCheckBoxMenuItem darkMode = new JCheckBoxMenuItem("Dark Mode");
        darkMode.addActionListener(e -> frame.toggleTheme());

        menu.add(dashboard);
        menu.add(queue);
        menu.add(history);
        menu.add(logs);
        menu.addSeparator();
        menu.add(darkMode);
        return menu;
    }

    private JMenu buildToolsMenu() {
        JMenu menu = new JMenu("Tools");
        JMenuItem settings = new JMenuItem("Settings");
        settings.addActionListener(e -> frame.showCard(MainFrame.CARD_SETTINGS));
        JMenuItem watcher = new JMenuItem("Folder Watcher");
        watcher.addActionListener(e -> frame.showCard(MainFrame.CARD_WATCHER));
        menu.add(settings);
        menu.add(watcher);
        return menu;
    }

    private JMenu buildHelpMenu() {
        JMenu menu = new JMenu("Help");

        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> showAbout());

        JMenuItem docs = new JMenuItem("Documentation");

        menu.add(docs);
        menu.addSeparator();
        menu.add(about);
        return menu;
    }

    private void showAbout() {
        JOptionPane.showMessageDialog(frame,
                "<html><b>Universal eBook Conversion Suite</b><br/>"
                        + "Version 1.0.0 Enterprise<br/><br/>"
                        + "Enterprise-grade eBook conversion and validation.<br/>"
                        + "Supports EPUB, PDF, DOCX, HTML, and 25+ formats.<br/><br/>"
                        + "&#169; 2024 Enterprise eBook Solutions</html>",
                "About",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
