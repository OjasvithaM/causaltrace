package com.causaltrace.visualization;

import com.causaltrace.simulation.ComparisonReport;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Visual side-by-side Graphics2D comparison bar chart contrasting
 * Original Scenario vs Counterfactual Modified Scenario metrics.
 */
public class ComparisonPanel extends JPanel {

    private ComparisonReport report;

    public ComparisonPanel() {
        setPreferredSize(new Dimension(760, 175));
        setOpaque(false);
    }

    public void setReport(ComparisonReport report) {
        this.report = report;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        g2.setColor(ThemePalette.bgCard());
        g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);
        g2.setColor(ThemePalette.borderSubtle());
        g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);

        if (report == null) {
            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString("Apply modifications and run simulation to compare Original vs Modified outcomes.", 20, h / 2);
            g2.dispose();
            return;
        }

        String[] labels = {"Events", "Dependencies", "Graph Cycles", "Findings"};
        int[] origVals = {
                report.getOriginalEvents().size(),
                report.getOriginalDependencies().size(),
                report.getOriginalGraphSummary().cycles().size(),
                report.getOriginalFindings().size()
        };
        int[] modVals = {
                report.getModifiedEvents().size(),
                report.getModifiedDependencies().size(),
                report.getModifiedGraphSummary().cycles().size(),
                report.getModifiedFindings().size()
        };

        int maxVal = 1;
        for (int v : origVals) maxVal = Math.max(maxVal, v);
        for (int v : modVals) maxVal = Math.max(maxVal, v);

        g2.setColor(ThemePalette.textPrimary());
        g2.setFont(ThemePalette.fontSubheading());
        g2.drawString("Original vs Counterfactual Comparison Metrics", 18, 26);

        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(ThemePalette.accentBlue());
        g2.fillRect(w - 220, 16, 12, 10);
        g2.setColor(ThemePalette.textMuted());
        g2.drawString("Original", w - 202, 25);

        g2.setColor(ThemePalette.accentCyan());
        g2.fillRect(w - 130, 16, 12, 10);
        g2.setColor(ThemePalette.textMuted());
        g2.drawString("Modified", w - 112, 25);

        int colW = (w - 60) / labels.length;
        int baseY = h - 32;
        int maxBarH = h - 76;

        for (int i = 0; i < labels.length; i++) {
            int x = 32 + i * colW;
            int h1 = (int) Math.round((origVals[i] / (double) maxVal) * maxBarH);
            int h2 = (int) Math.round((modVals[i] / (double) maxVal) * maxBarH);

            g2.setColor(ThemePalette.accentBlue());
            g2.fillRoundRect(x + 12, baseY - Math.max(4, h1), 28, Math.max(4, h1), 5, 5);
            g2.setColor(ThemePalette.textPrimary());
            g2.setFont(ThemePalette.fontMono());
            g2.drawString(String.valueOf(origVals[i]), x + 20, baseY - Math.max(4, h1) - 5);

            g2.setColor(ThemePalette.accentCyan());
            g2.fillRoundRect(x + 48, baseY - Math.max(4, h2), 28, Math.max(4, h2), 5, 5);
            g2.setColor(ThemePalette.textPrimary());
            g2.drawString(String.valueOf(modVals[i]), x + 56, baseY - Math.max(4, h2) - 5);

            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString(labels[i], x + 10, baseY + 18);
        }
        g2.dispose();
    }
}
