package com.causaltrace.ui;

import com.causaltrace.config.AppLogger;
import com.causaltrace.controller.InvestigationController;
import com.causaltrace.visualization.ThemePalette;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * Settings Panel for theme switching, SQLite database inspection, local log file location,
 * and restoring built-in demonstration scenarios.
 */
public class SettingsPanel extends JPanel {

    public SettingsPanel(InvestigationController controller, Runnable onThemeToggled) {
        setLayout(new BorderLayout(16, 16));
        setBackground(ThemePalette.bgCanvas());
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        add(ThemePalette.titleLabel("Laboratory Settings & Diagnostics"), BorderLayout.NORTH);

        JPanel card = ThemePalette.createCardPanel();
        card.setLayout(new GridLayout(6, 1, 10, 10));

        JLabel lblDb = new JLabel("SQLite JDBC Endpoint: " + controller.getService().getDatabaseManager().getJdbcUrl());
        lblDb.setForeground(ThemePalette.textPrimary());
        lblDb.setFont(ThemePalette.fontMono());

        JLabel lblLog = new JLabel("Local File Log Path: " + AppLogger.getActiveLogPath());
        lblLog.setForeground(ThemePalette.textPrimary());
        lblLog.setFont(ThemePalette.fontMono());

        JLabel lblMethodology = new JLabel("Analysis Integrity: All root cause findings are rule-based hypotheses; temporal precedence does not imply causation.");
        lblMethodology.setForeground(ThemePalette.textMuted());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        JButton btnTheme = ThemePalette.primaryButton("Toggle Dark Navy / Charcoal Contrast");
        btnTheme.addActionListener(e -> {
            ThemePalette.highContrastMode = !ThemePalette.highContrastMode;
            onThemeToggled.run();
        });
        JButton btnReseed = ThemePalette.secondaryButton("Re-seed Built-in Scenarios A, B, C");
        btnReseed.addActionListener(e -> {
            controller.getService().reseedBuiltInScenarios();
            JOptionPane.showMessageDialog(this, "Built-in Scenarios A, B, and C restored.", "Scenarios Seeded", JOptionPane.INFORMATION_MESSAGE);
        });
        actions.add(btnTheme);
        actions.add(btnReseed);

        card.add(lblDb);
        card.add(lblLog);
        card.add(lblMethodology);
        card.add(actions);

        add(card, BorderLayout.CENTER);
    }
}
