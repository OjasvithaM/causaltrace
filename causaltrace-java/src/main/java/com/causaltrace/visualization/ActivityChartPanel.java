package com.causaltrace.visualization;

import com.causaltrace.model.Event;
import com.causaltrace.model.InvestigationStatus;
import com.causaltrace.model.Severity;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Graphics2D dashboard visualization rendering real database-backed charts:
 * Event Severity Activity Histogram and Investigation Status Distribution.
 */
public class ActivityChartPanel extends JPanel {

    private List<Event> events = List.of();
    private Map<InvestigationStatus, Integer> statusDistribution = new EnumMap<>(InvestigationStatus.class);

    public ActivityChartPanel() {
        setPreferredSize(new Dimension(760, 230));
        setOpaque(false);
    }

    public void setChartData(List<Event> events, Map<InvestigationStatus, Integer> statusDistribution) {
        this.events = events == null ? List.of() : events;
        this.statusDistribution = statusDistribution == null ? Map.of() : statusDistribution;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int splitX = (int) (w * 0.56);

        // Left card: Events by Severity
        drawCard(g2, 0, 0, splitX - 10, h);
        g2.setColor(ThemePalette.textPrimary());
        g2.setFont(ThemePalette.fontSubheading());
        g2.drawString("Event Activity by Severity (Persisted Records)", 16, 26);

        Map<Severity, Integer> sevCounts = new EnumMap<>(Severity.class);
        for (Severity s : Severity.values()) sevCounts.put(s, 0);
        for (Event e : events) sevCounts.merge(e.getSeverity(), 1, Integer::sum);

        int maxCount = Math.max(1, sevCounts.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        int chartX = 24;
        int chartY = 48;
        int chartW = splitX - 58;
        int chartH = h - 88;
        int barGap = 16;
        int barW = Math.max(24, (chartW - barGap * (Severity.values().length - 1)) / Severity.values().length);

        Severity[] severities = Severity.values();
        for (int i = 0; i < severities.length; i++) {
            Severity sev = severities[i];
            int count = sevCounts.getOrDefault(sev, 0);
            int barHeight = (int) Math.round((count / (double) maxCount) * (chartH - 16));
            int bx = chartX + i * (barW + barGap);
            int by = chartY + chartH - barHeight;

            g2.setColor(ThemePalette.bgElevated());
            g2.fillRoundRect(bx, chartY, barW, chartH, 6, 6);

            g2.setColor(ThemePalette.severityColor(sev));
            g2.fillRoundRect(bx, by, barW, Math.max(4, barHeight), 6, 6);

            g2.setColor(ThemePalette.textPrimary());
            g2.setFont(new Font("Monospaced", Font.BOLD, 12));
            g2.drawString(String.valueOf(count), bx + barW / 2 - 4, Math.max(chartY + 14, by - 5));

            g2.setColor(ThemePalette.textMuted());
            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g2.drawString(sev.getDisplayName(), bx + 2, chartY + chartH + 18);
        }

        // Right card: Investigation Status Distribution
        int rx = splitX + 6;
        int rw = w - rx;
        drawCard(g2, rx, 0, rw, h);
        g2.setColor(ThemePalette.textPrimary());
        g2.setFont(ThemePalette.fontSubheading());
        g2.drawString("Investigation Status Distribution", rx + 16, 26);

        int totalInv = Math.max(1, statusDistribution.values().stream().mapToInt(Integer::intValue).sum());
        int rowY = 56;
        Color[] colors = {
                ThemePalette.accentCyan(),
                ThemePalette.accentBlue(),
                ThemePalette.accentViolet(),
                new Color(16, 185, 129)
        };
        InvestigationStatus[] statuses = InvestigationStatus.values();
        for (int i = 0; i < statuses.length; i++) {
            InvestigationStatus st = statuses[i];
            int count = statusDistribution.getOrDefault(st, 0);
            double ratio = count / (double) totalInv;

            g2.setColor(ThemePalette.textPrimary());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString(st.getDisplayName(), rx + 18, rowY + 12);

            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontMono());
            g2.drawString(count + " (" + Math.round(ratio * 100) + "%)", rx + rw - 86, rowY + 12);

            int trackX = rx + 18;
            int trackW = rw - 36;
            g2.setColor(ThemePalette.bgElevated());
            g2.fillRoundRect(trackX, rowY + 18, trackW, 10, 5, 5);
            g2.setColor(colors[i % colors.length]);
            g2.fillRoundRect(trackX, rowY + 18, (int) Math.round(trackW * ratio), 10, 5, 5);
            rowY += 40;
        }

        g2.dispose();
    }

    private void drawCard(Graphics2D g2, int x, int y, int w, int h) {
        g2.setColor(ThemePalette.bgCard());
        g2.fillRoundRect(x, y, w - 1, h - 1, 12, 12);
        g2.setColor(ThemePalette.borderSubtle());
        g2.drawRoundRect(x, y, w - 1, h - 1, 12, 12);
    }
}
