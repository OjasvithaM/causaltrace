package com.causaltrace.visualization;

import com.causaltrace.model.Event;
import com.causaltrace.model.Severity;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Interactive chronological Graphics2D timeline with zoom, pan, severity highlighting,
 * category tracks, and clickable event selection.
 */
public class TimelinePanel extends JPanel {

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.of("UTC"));

    private List<Event> events = List.of();
    private String selectedEventId;
    private double zoomFactor = 1.0;
    private int panOffsetX = 0;
    private Point lastDragPoint;
    private final Map<Rectangle, Event> hitBoxes = new LinkedHashMap<>();
    private Consumer<Event> onEventSelected;

    public TimelinePanel() {
        setPreferredSize(new Dimension(820, 290));
        setBackground(ThemePalette.bgCard());

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                lastDragPoint = e.getPoint();
                for (Map.Entry<Rectangle, Event> entry : hitBoxes.entrySet()) {
                    if (entry.getKey().contains(e.getPoint())) {
                        selectedEventId = entry.getValue().getId();
                        repaint();
                        if (onEventSelected != null) {
                            onEventSelected.accept(entry.getValue());
                        }
                        return;
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastDragPoint != null) {
                    panOffsetX += (e.getX() - lastDragPoint.x);
                    lastDragPoint = e.getPoint();
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(e -> {
            zoomFactor = Math.max(0.6, Math.min(4.0, zoomFactor + (e.getWheelRotation() < 0 ? 0.2 : -0.2)));
            repaint();
        });
    }

    public void setOnEventSelected(Consumer<Event> onEventSelected) {
        this.onEventSelected = onEventSelected;
    }

    public void setEvents(List<Event> events) {
        this.events = events == null ? List.of() : events.stream()
                .sorted(Comparator.comparing(Event::getTimestamp))
                .toList();
        this.panOffsetX = 0;
        repaint();
    }

    public void setZoomFactor(double zoomFactor) {
        this.zoomFactor = Math.max(0.6, Math.min(4.0, zoomFactor));
        repaint();
    }

    public void resetView() {
        this.zoomFactor = 1.0;
        this.panOffsetX = 0;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        hitBoxes.clear();

        int w = getWidth();
        int h = getHeight();
        g2.setColor(ThemePalette.bgCard());
        g2.fillRect(0, 0, w, h);

        if (events.isEmpty()) {
            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString("No events match the active filters. Add or import events to render the timeline.", 24, h / 2);
            g2.dispose();
            return;
        }

        int leftPad = 60;
        int rightPad = 60;
        int axisY = h - 46;
        int usableW = (int) ((w - leftPad - rightPad) * zoomFactor);

        // Axis line
        g2.setColor(ThemePalette.borderSubtle());
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(24, axisY, w - 24, axisY);

        long totalMillis = Math.max(1000L, Duration.between(
                events.get(0).getTimestamp(),
                events.get(events.size() - 1).getTimestamp()).toMillis());

        // Group lanes by source component
        List<String> components = new ArrayList<>();
        for (Event e : events) {
            if (!components.contains(e.getSourceComponent())) {
                components.add(e.getSourceComponent());
            }
        }

        int topPad = 30;
        int trackHeight = Math.max(28, (axisY - topPad - 12) / Math.max(1, components.size()));

        for (int c = 0; c < components.size(); c++) {
            int laneY = topPad + c * trackHeight;
            g2.setColor(new Color(51, 65, 85, 90));
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(24, laneY + trackHeight / 2, w - 24, laneY + trackHeight / 2);
            g2.setColor(ThemePalette.textMuted());
            g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g2.drawString(components.get(c), 12, laneY + trackHeight / 2 - 4);
        }

        for (Event ev : events) {
            long offsetMillis = Duration.between(events.get(0).getTimestamp(), ev.getTimestamp()).toMillis();
            double ratio = offsetMillis / (double) totalMillis;
            int x = leftPad + panOffsetX + (int) Math.round(ratio * usableW);
            int laneIdx = components.indexOf(ev.getSourceComponent());
            int y = topPad + laneIdx * trackHeight + trackHeight / 2;

            boolean isSelected = ev.getId().equals(selectedEventId);
            boolean highSev = ev.getSeverity() == Severity.CRITICAL || ev.getSeverity() == Severity.HIGH;
            int radius = highSev ? 10 : 8;

            // Vertical stem to axis
            g2.setColor(new Color(148, 163, 184, 65));
            g2.drawLine(x, y + radius, x, axisY);

            if (isSelected) {
                g2.setColor(new Color(56, 189, 248, 85));
                g2.fillOval(x - radius - 6, y - radius - 6, (radius + 6) * 2, (radius + 6) * 2);
            }

            Color nodeColor = ThemePalette.severityColor(ev.getSeverity());
            g2.setColor(nodeColor);
            g2.fillOval(x - radius, y - radius, radius * 2, radius * 2);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(isSelected ? 2.5f : 1.2f));
            g2.drawOval(x - radius, y - radius, radius * 2, radius * 2);

            g2.setFont(new Font("Monospaced", Font.BOLD, 10));
            g2.setColor(ThemePalette.textPrimary());
            g2.drawString(ev.getId(), x - 20, y - radius - 5);

            g2.setColor(ThemePalette.textMuted());
            g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g2.drawString(TIME_FMT.format(ev.getTimestamp()), x - 24, axisY + 18);

            hitBoxes.put(new Rectangle(x - radius - 4, y - radius - 4, (radius + 4) * 2, (radius + 4) * 2), ev);
        }

        g2.setColor(ThemePalette.textMuted());
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Scroll wheel: zoom (" + String.format("%.1fx", zoomFactor) + ") | Drag: pan | Click node: inspect", 16, h - 8);
        g2.dispose();
    }
}
