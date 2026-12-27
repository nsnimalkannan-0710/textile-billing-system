package com.textilebilling.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Window;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Shared visual design tokens and Swing helper factories for a modern desktop POS experience.
 */
public final class Theme {
    public static final Color SIDEBAR_BG = new Color(30, 41, 59);       // Slate 800
    public static final Color SIDEBAR_ACTIVE = new Color(15, 118, 110); // Teal 700
    public static final Color SIDEBAR_HOVER = new Color(51, 65, 85);    // Slate 700
    public static final Color SIDEBAR_TEXT = new Color(226, 232, 240);  // Slate 200
    public static final Color SIDEBAR_MUTED = new Color(148, 163, 184); // Slate 400

    public static final Color APP_BG = new Color(241, 245, 249);        // Slate 100
    public static final Color CARD_BG = Color.WHITE;
    public static final Color BORDER = new Color(226, 232, 240);        // Slate 200
    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);     // Slate 900
    public static final Color TEXT_SECONDARY = new Color(71, 85, 105);  // Slate 600

    public static final Color PRIMARY = new Color(15, 118, 110);        // Teal 700
    public static final Color PRIMARY_DARK = new Color(17, 94, 89);     // Teal 800
    public static final Color INFO = new Color(37, 99, 235);            // Blue 600
    public static final Color SUCCESS_BG = new Color(220, 252, 231);    // Green 100
    public static final Color SUCCESS_FG = new Color(22, 101, 52);      // Green 800
    public static final Color WARNING_BG = new Color(254, 243, 199);    // Amber 100
    public static final Color WARNING_FG = new Color(146, 64, 14);      // Amber 800
    public static final Color DANGER = new Color(190, 18, 60);          // Rose 700
    public static final Color DANGER_BG = new Color(255, 228, 230);     // Rose 100
    public static final Color DANGER_FG = new Color(159, 18, 57);       // Rose 800

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_SECTION = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_KPI = new Font("Segoe UI", Font.BOLD, 24);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);

    private Theme() {
    }

    public static JPanel card() {
        JPanel panel = new JPanel();
        panel.setBackground(CARD_BG);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER, 1, true),
                new EmptyBorder(14, 16, 14, 16)
        ));
        return panel;
    }

    public static JPanel kpiCard(String title, JLabel valueLabel, String hint, Color accentColor) {
        JPanel outer = new JPanel(new BorderLayout(0, 4));
        outer.setBackground(CARD_BG);
        outer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER, 1),
                        new EmptyBorder(12, 16, 12, 16)
                )
        ));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
        titleLbl.setForeground(TEXT_SECONDARY);

        valueLabel.setFont(FONT_KPI);
        valueLabel.setForeground(TEXT_PRIMARY);

        JLabel hintLbl = new JLabel(hint);
        hintLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        hintLbl.setForeground(SIDEBAR_MUTED);

        outer.add(titleLbl, BorderLayout.NORTH);
        outer.add(valueLabel, BorderLayout.CENTER);
        outer.add(hintLbl, BorderLayout.SOUTH);
        return outer;
    }

    public static JButton primaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(PRIMARY);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 16, 8, 16));
        return btn;
    }

    public static JButton secondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BODY);
        btn.setBackground(Color.WHITE);
        btn.setForeground(TEXT_PRIMARY);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(203, 213, 225), 1, true),
                new EmptyBorder(7, 14, 7, 14)
        ));
        return btn;
    }

    public static JButton dangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(DANGER);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        return btn;
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(30);
        table.setFont(FONT_BODY);
        table.setGridColor(new Color(241, 245, 249));
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(new Color(204, 251, 241));
        table.setSelectionForeground(TEXT_PRIMARY);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        table.getTableHeader().setBackground(new Color(248, 250, 252));
        table.getTableHeader().setForeground(TEXT_SECONDARY);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        table.getTableHeader().setReorderingAllowed(false);
    }

    public static DefaultTableCellRenderer rightAlignedRenderer() {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setHorizontalAlignment(JLabel.RIGHT);
        return r;
    }

    public static DefaultTableCellRenderer centerAlignedRenderer() {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setHorizontalAlignment(JLabel.CENTER);
        return r;
    }

    public static JPanel pageHeader(String title, String subtitle, Component rightAction) {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(0, 0, 14, 0));

        JPanel left = new JPanel(new BorderLayout(0, 2));
        left.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(FONT_TITLE);
        t.setForeground(TEXT_PRIMARY);
        JLabel s = new JLabel(subtitle);
        s.setFont(FONT_SUBTITLE);
        s.setForeground(TEXT_SECONDARY);
        left.add(t, BorderLayout.NORTH);
        left.add(s, BorderLayout.SOUTH);

        header.add(left, BorderLayout.WEST);
        if (rightAction != null) {
            header.add(rightAction, BorderLayout.EAST);
        }
        return header;
    }

    public static void showError(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.ERROR_MESSAGE);
    }

    public static void showInfo(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static List<Image> loadAppIcons() {
        String[] paths = {
                "/icons/app-icon-16.png",
                "/icons/app-icon-32.png",
                "/icons/app-icon-48.png",
                "/icons/app-icon-64.png",
                "/icons/app-icon-128.png",
                "/icons/app-icon.png"
        };
        List<Image> icons = new ArrayList<>();
        for (String path : paths) {
            URL url = Theme.class.getResource(path);
            if (url != null) {
                try {
                    Image img = ImageIO.read(url);
                    if (img != null) {
                        icons.add(img);
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return icons;
    }

    public static void applyAppIcon(Window window) {
        List<Image> icons = loadAppIcons();
        if (!icons.isEmpty() && window != null) {
            window.setIconImages(icons);
        }
    }

    public static void applyTaskbarIcon() {
        try {
            if (Taskbar.isTaskbarSupported()) {
                Taskbar taskbar = Taskbar.getTaskbar();
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    List<Image> icons = loadAppIcons();
                    if (!icons.isEmpty()) {
                        taskbar.setIconImage(icons.get(icons.size() - 1));
                    }
                }
            }
        } catch (Exception ignored) {
            // Safely ignore on platforms where Taskbar icon override is unsupported
        }
    }
}
