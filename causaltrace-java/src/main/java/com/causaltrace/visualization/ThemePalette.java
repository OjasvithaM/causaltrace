package com.causaltrace.visualization;

import com.causaltrace.model.Severity;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Unified dark-navy investigation palette, typography, and Swing component styling helpers.
 * Supports switching between Dark Navy (default) and High-Contrast Charcoal theme.
 */
public final class ThemePalette {

    public static boolean highContrastMode = false;

    public static Color bgCanvas() {
        return highContrastMode ? new Color(18, 20, 26) : new Color(11, 17, 32);
    }

    public static Color bgSidebar() {
        return highContrastMode ? new Color(24, 27, 36) : new Color(15, 23, 42);
    }

    public static Color bgCard() {
        return highContrastMode ? new Color(34, 38, 49) : new Color(24, 34, 54);
    }

    public static Color bgElevated() {
        return highContrastMode ? new Color(46, 51, 66) : new Color(30, 41, 59);
    }

    public static Color borderSubtle() {
        return highContrastMode ? new Color(75, 85, 105) : new Color(51, 65, 85);
    }

    public static Color textPrimary() {
        return new Color(241, 245, 249);
    }

    public static Color textMuted() {
        return new Color(148, 163, 184);
    }

    public static Color accentBlue() {
        return new Color(59, 130, 246);
    }

    public static Color accentCyan() {
        return new Color(6, 182, 212);
    }

    public static Color accentViolet() {
        return new Color(139, 92, 246);
    }

    public static Color severityColor(Severity severity) {
        if (severity == null) return accentCyan();
        return switch (severity) {
            case CRITICAL -> new Color(239, 68, 68);
            case HIGH -> new Color(245, 158, 11);
            case MEDIUM -> accentViolet();
            case LOW -> accentBlue();
            case INFO -> accentCyan();
        };
    }

    public static Font fontHeading() {
        return new Font("SansSerif", Font.BOLD, 18);
    }

    public static Font fontSubheading() {
        return new Font("SansSerif", Font.BOLD, 14);
    }

    public static Font fontBody() {
        return new Font("SansSerif", Font.PLAIN, 13);
    }

    public static Font fontMono() {
        return new Font("Monospaced", Font.PLAIN, 12);
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderSubtle(), 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16)
        );
    }

    public static JPanel createCardPanel() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bgCard());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(borderSubtle());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return panel;
    }

    public static JButton primaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(accentBlue());
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static JButton secondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(bgElevated());
        btn.setForeground(textPrimary());
        btn.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderSubtle(), 1, true),
                BorderFactory.createEmptyBorder(7, 13, 7, 13)
        ));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public static void styleTable(JTable table) {
        table.setBackground(bgCard());
        table.setForeground(textPrimary());
        table.setGridColor(borderSubtle());
        table.setSelectionBackground(new Color(37, 99, 235, 110));
        table.setSelectionForeground(Color.WHITE);
        table.setRowHeight(30);
        table.setFont(fontBody());
        table.getTableHeader().setBackground(bgElevated());
        table.getTableHeader().setForeground(textMuted());
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
    }

    public static JLabel titleLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setForeground(textPrimary());
        lbl.setFont(fontHeading());
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private ThemePalette() {
    }
}
