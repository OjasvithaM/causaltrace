package com.causaltrace.visualization;

import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;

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
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Interactive Causal Tree Visualizer anchored on a selected focal failure/outcome event.
 * Supports expand/collapse branches, solid confirmed edges vs dashed inferred hypotheses,
 * automatic tree layout, and click-to-inspect node selection.
 */
public class CausalTreePanel extends JPanel {

    private List<Event> events = List.of();
    private List<Dependency> dependencies = List.of();
    private String focalEventId;
    private String selectedEventId;
    private final Set<String> collapsedNodeIds = new HashSet<>();
    private final Map<Rectangle, Event> nodeHitBoxes = new LinkedHashMap<>();
    private final Map<Rectangle, String> toggleHitBoxes = new LinkedHashMap<>();
    private Consumer<Event> onNodeSelected;

    public CausalTreePanel() {
        setPreferredSize(new Dimension(760, 420));
        setBackground(ThemePalette.bgCard());

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                for (Map.Entry<Rectangle, String> toggle : toggleHitBoxes.entrySet()) {
                    if (toggle.getKey().contains(e.getPoint())) {
                        String id = toggle.getValue();
                        if (!collapsedNodeIds.add(id)) {
                            collapsedNodeIds.remove(id);
                        }
                        repaint();
                        return;
                    }
                }
                for (Map.Entry<Rectangle, Event> entry : nodeHitBoxes.entrySet()) {
                    if (entry.getKey().contains(e.getPoint())) {
                        selectedEventId = entry.getValue().getId();
                        repaint();
                        if (onNodeSelected != null) {
                            onNodeSelected.accept(entry.getValue());
                        }
                        return;
                    }
                }
            }
        });
    }

    public void setOnNodeSelected(Consumer<Event> onNodeSelected) {
        this.onNodeSelected = onNodeSelected;
    }

    public void setTreeData(List<Event> events, List<Dependency> dependencies, String focalEventId) {
        this.events = events == null ? List.of() : events;
        this.dependencies = dependencies == null ? List.of() : dependencies;
        this.focalEventId = focalEventId;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        nodeHitBoxes.clear();
        toggleHitBoxes.clear();

        int w = getWidth();
        int h = getHeight();
        g2.setColor(ThemePalette.bgCard());
        g2.fillRect(0, 0, w, h);

        if (events.isEmpty() || focalEventId == null || focalEventId.isBlank()) {
            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString("Select a focal outcome event to build the hypothesized Causal Tree.", 24, h / 2);
            g2.dispose();
            return;
        }

        Map<String, Event> eventMap = new LinkedHashMap<>();
        for (Event e : events) eventMap.put(e.getId(), e);
        if (!eventMap.containsKey(focalEventId)) {
            g2.dispose();
            return;
        }

        // Build incoming tree (ancestors feeding into focal node) avoiding cycles on tree expansion
        Map<String, List<Dependency>> incomingByTarget = new HashMap<>();
        for (Dependency d : dependencies) {
            incomingByTarget.computeIfAbsent(d.getTargetEventId(), k -> new ArrayList<>()).add(d);
        }

        List<List<TreePlacement>> levels = new ArrayList<>();
        Set<String> visitedInTree = new HashSet<>();
        buildLevels(focalEventId, 0, incomingByTarget, visitedInTree, levels, null);

        int boxW = 166;
        int boxH = 54;
        int levelGapY = Math.max(82, (h - 70) / Math.max(1, levels.size()));
        Map<String, Point> centers = new HashMap<>();

        // Assign positions (root at top, contributing ancestors below)
        for (int lvl = 0; lvl < levels.size(); lvl++) {
            List<TreePlacement> row = levels.get(lvl);
            int totalW = row.size() * boxW + Math.max(0, row.size() - 1) * 24;
            int startX = Math.max(20, (w - totalW) / 2);
            int y = 26 + lvl * levelGapY;
            for (int i = 0; i < row.size(); i++) {
                TreePlacement tp = row.get(i);
                int x = startX + i * (boxW + 24);
                centers.put(tp.nodeId + "@" + lvl + ":" + i, new Point(x + boxW / 2, y + boxH / 2));
                tp.x = x;
                tp.y = y;
            }
        }

        // Draw edges first
        Stroke solidStroke = new BasicStroke(2f);
        Stroke dashedStroke = new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 5f}, 0f);

        for (List<TreePlacement> row : levels) {
            for (TreePlacement tp : row) {
                if (tp.parentPlacement != null && tp.viaDependency != null) {
                    int x1 = tp.x + boxW / 2;
                    int y1 = tp.y;
                    int x2 = tp.parentPlacement.x + boxW / 2;
                    int y2 = tp.parentPlacement.y + boxH;

                    boolean confirmed = tp.viaDependency.isConfirmed();
                    g2.setStroke(confirmed ? solidStroke : dashedStroke);
                    g2.setColor(confirmed ? ThemePalette.accentCyan() : ThemePalette.accentViolet());
                    g2.drawLine(x1, y1, x2, y2);

                    g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                    String edgeLabel = tp.viaDependency.getDependencyType().getDisplayName()
                            + (confirmed ? " (Confirmed)" : " (Inferred)");
                    g2.drawString(edgeLabel, (x1 + x2) / 2 - 42, (y1 + y2) / 2);
                }
            }
        }

        // Draw nodes
        g2.setStroke(solidStroke);
        for (int lvl = 0; lvl < levels.size(); lvl++) {
            for (TreePlacement tp : levels.get(lvl)) {
                Event ev = eventMap.get(tp.nodeId);
                if (ev == null) continue;
                boolean isRoot = lvl == 0;
                boolean isSelected = ev.getId().equals(selectedEventId);

                g2.setColor(isRoot ? new Color(30, 58, 138) : ThemePalette.bgElevated());
                g2.fillRoundRect(tp.x, tp.y, boxW, boxH, 10, 10);

                Color borderColor = isSelected ? Color.WHITE : ThemePalette.severityColor(ev.getSeverity());
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(isSelected ? 2.5f : 1.6f));
                g2.drawRoundRect(tp.x, tp.y, boxW, boxH, 10, 10);

                g2.setColor(ThemePalette.textPrimary());
                g2.setFont(new Font("Monospaced", Font.BOLD, 11));
                g2.drawString(ev.getId() + (isRoot ? " [FOCAL]" : ""), tp.x + 8, tp.y + 18);

                g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
                String shortName = ev.getName().length() > 22 ? ev.getName().substring(0, 20) + ".." : ev.getName();
                g2.drawString(shortName, tp.x + 8, tp.y + 34);

                g2.setColor(ThemePalette.textMuted());
                g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
                g2.drawString(ev.getSourceComponent() + " | " + ev.getSeverity(), tp.x + 8, tp.y + 47);

                nodeHitBoxes.put(new Rectangle(tp.x, tp.y, boxW, boxH), ev);

                List<Dependency> children = incomingByTarget.getOrDefault(ev.getId(), List.of());
                if (!children.isEmpty()) {
                    Rectangle toggleRect = new Rectangle(tp.x + boxW - 22, tp.y + 4, 18, 16);
                    g2.setColor(ThemePalette.bgCard());
                    g2.fillRoundRect(toggleRect.x, toggleRect.y, toggleRect.width, toggleRect.height, 4, 4);
                    g2.setColor(ThemePalette.accentCyan());
                    g2.drawString(collapsedNodeIds.contains(ev.getId()) ? "+" : "-", toggleRect.x + 6, toggleRect.y + 12);
                    toggleHitBoxes.put(toggleRect, ev.getId());
                }
            }
        }

        // Legend
        g2.setColor(ThemePalette.textMuted());
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Solid Cyan: Confirmed input dependency  |  Dashed Violet: Inferred hypothesis  |  Click +/- to collapse branch", 16, h - 10);
        g2.dispose();
    }

    private void buildLevels(String nodeId, int depth, Map<String, List<Dependency>> incomingByTarget,
                             Set<String> visitedInTree, List<List<TreePlacement>> levels, TreePlacement parent) {
        if (depth > 5 || !visitedInTree.add(nodeId)) {
            return;
        }
        while (levels.size() <= depth) {
            levels.add(new ArrayList<>());
        }
        Dependency via = parent == null ? null : incomingByTarget.getOrDefault(parent.nodeId, List.of()).stream()
                .filter(d -> d.getSourceEventId().equals(nodeId))
                .findFirst().orElse(null);
        TreePlacement tp = new TreePlacement(nodeId, parent, via);
        levels.get(depth).add(tp);

        if (collapsedNodeIds.contains(nodeId)) {
            return;
        }
        for (Dependency dep : incomingByTarget.getOrDefault(nodeId, List.of())) {
            buildLevels(dep.getSourceEventId(), depth + 1, incomingByTarget, visitedInTree, levels, tp);
        }
    }

    private static class TreePlacement {
        final String nodeId;
        final TreePlacement parentPlacement;
        final Dependency viaDependency;
        int x;
        int y;

        TreePlacement(String nodeId, TreePlacement parentPlacement, Dependency viaDependency) {
            this.nodeId = nodeId;
            this.parentPlacement = parentPlacement;
            this.viaDependency = viaDependency;
        }
    }
}
