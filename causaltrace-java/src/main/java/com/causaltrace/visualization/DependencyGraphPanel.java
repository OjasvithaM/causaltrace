package com.causaltrace.visualization;

import com.causaltrace.algorithms.Graph;
import com.causaltrace.algorithms.GraphEdge;
import com.causaltrace.algorithms.GraphNode;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Interactive Dependency Graph Explorer supporting zoom, pan, node selection,
 * highlighted DFS/BFS/dependency-chain paths, and warning markers for cyclic/suspicious edges.
 */
public class DependencyGraphPanel extends JPanel {

    private Graph graph = new Graph();
    private final Map<String, Point> nodePositions = new HashMap<>();
    private final Set<String> highlightedNodes = new HashSet<>();
    private final Set<String> suspiciousEdgeIds = new HashSet<>();
    private String selectedNodeId;
    private double zoom = 1.0;
    private int panX = 0;
    private int panY = 0;
    private Point lastDrag;
    private Consumer<String> onNodeSelected;

    public DependencyGraphPanel() {
        setPreferredSize(new Dimension(760, 420));
        setBackground(ThemePalette.bgCard());

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                lastDrag = e.getPoint();
                String hit = findNodeAt(e.getX(), e.getY());
                if (hit != null) {
                    selectedNodeId = hit;
                    repaint();
                    if (onNodeSelected != null) {
                        onNodeSelected.accept(hit);
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (lastDrag != null) {
                    panX += e.getX() - lastDrag.x;
                    panY += e.getY() - lastDrag.y;
                    lastDrag = e.getPoint();
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(e -> {
            zoom = Math.max(0.5, Math.min(2.5, zoom + (e.getWheelRotation() < 0 ? 0.15 : -0.15)));
            repaint();
        });
    }

    public void setOnNodeSelected(Consumer<String> onNodeSelected) {
        this.onNodeSelected = onNodeSelected;
    }

    public void setGraphData(Graph graph, List<String> suspiciousEdges, List<String> highlightedPath) {
        this.graph = graph == null ? new Graph() : graph;
        this.suspiciousEdgeIds.clear();
        if (suspiciousEdges != null) {
            this.suspiciousEdgeIds.addAll(suspiciousEdges);
        }
        this.highlightedNodes.clear();
        if (highlightedPath != null) {
            this.highlightedNodes.addAll(highlightedPath);
        }
        layoutCircular();
        repaint();
    }

    public void setHighlightedNodes(List<String> nodeIds) {
        this.highlightedNodes.clear();
        if (nodeIds != null) {
            this.highlightedNodes.addAll(nodeIds);
        }
        repaint();
    }

    public void resetView() {
        zoom = 1.0;
        panX = 0;
        panY = 0;
        repaint();
    }

    private void layoutCircular() {
        nodePositions.clear();
        List<GraphNode> nodes = new ArrayList<>(graph.getNodes());
        int n = nodes.size();
        if (n == 0) return;
        int cx = Math.max(340, getWidth() / 2);
        int cy = Math.max(200, getHeight() / 2);
        int rx = Math.max(150, cx - 120);
        int ry = Math.max(110, cy - 80);
        for (int i = 0; i < n; i++) {
            double angle = (2 * Math.PI * i / n) - Math.PI / 2;
            int x = cx + (int) (rx * Math.cos(angle));
            int y = cy + (int) (ry * Math.sin(angle));
            nodePositions.put(nodes.get(i).getId(), new Point(x, y));
        }
    }

    private Point toScreen(Point world) {
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        int sx = (int) ((world.x - cx) * zoom + cx + panX);
        int sy = (int) ((world.y - cy) * zoom + cy + panY);
        return new Point(sx, sy);
    }

    private String findNodeAt(int mx, int my) {
        for (Map.Entry<String, Point> entry : nodePositions.entrySet()) {
            Point p = toScreen(entry.getValue());
            if (Math.hypot(mx - p.x, my - p.y) <= 28 * zoom) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (nodePositions.isEmpty() && graph.getNodeCount() > 0) {
            layoutCircular();
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(ThemePalette.bgCard());
        g2.fillRect(0, 0, getWidth(), getHeight());

        if (graph.getNodeCount() == 0) {
            g2.setColor(ThemePalette.textMuted());
            g2.setFont(ThemePalette.fontBody());
            g2.drawString("No events in graph yet.", 24, getHeight() / 2);
            g2.dispose();
            return;
        }

        // Draw directed edges
        for (GraphEdge edge : graph.getAllEdges()) {
            Point srcW = nodePositions.get(edge.getSourceId());
            Point tgtW = nodePositions.get(edge.getTargetId());
            if (srcW == null || tgtW == null) continue;
            Point src = toScreen(srcW);
            Point tgt = toScreen(tgtW);

            boolean suspicious = suspiciousEdgeIds.contains(edge.getId());
            boolean highlighted = highlightedNodes.contains(edge.getSourceId()) && highlightedNodes.contains(edge.getTargetId());

            Color edgeColor = suspicious ? new Color(239, 68, 68)
                    : (highlighted ? ThemePalette.accentCyan()
                    : (edge.isConfirmed() ? ThemePalette.accentBlue() : ThemePalette.accentViolet()));
            g2.setColor(edgeColor);
            g2.setStroke(new BasicStroke(highlighted || suspicious ? 2.6f : 1.6f));
            drawArrow(g2, src.x, src.y, tgt.x, tgt.y, (int) (26 * zoom));

            int mx = (src.x + tgt.x) / 2;
            int my = (src.y + tgt.y) / 2;
            g2.setFont(new Font("SansSerif", Font.BOLD, 10));
            String lbl = edge.getLabel() + (suspicious ? " [!]" : "");
            g2.drawString(lbl, mx - 24, my - 6);
        }

        // Draw nodes
        int r = (int) (24 * zoom);
        for (GraphNode node : graph.getNodes()) {
            Point p = toScreen(nodePositions.get(node.getId()));
            boolean isSelected = node.getId().equals(selectedNodeId);
            boolean isHighlighted = highlightedNodes.contains(node.getId());

            if (isSelected || isHighlighted) {
                g2.setColor(new Color(6, 182, 212, 80));
                g2.fillOval(p.x - r - 6, p.y - r - 6, (r + 6) * 2, (r + 6) * 2);
            }

            g2.setColor(ThemePalette.bgElevated());
            g2.fillOval(p.x - r, p.y - r, r * 2, r * 2);
            g2.setColor(isSelected ? Color.WHITE : ThemePalette.severityColor(node.getEvent().getSeverity()));
            g2.setStroke(new BasicStroke(isSelected ? 2.8f : 2f));
            g2.drawOval(p.x - r, p.y - r, r * 2, r * 2);

            g2.setColor(ThemePalette.textPrimary());
            g2.setFont(new Font("Monospaced", Font.BOLD, 10));
            g2.drawString(node.getId(), p.x - 20, p.y + 4);

            g2.setColor(ThemePalette.textMuted());
            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            String title = node.getLabel().length() > 18 ? node.getLabel().substring(0, 16) + ".." : node.getLabel();
            g2.drawString(title, p.x - 36, p.y + r + 14);
        }

        g2.setColor(ThemePalette.textMuted());
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.drawString("Red edges [!]: Suspicious / Cyclic  |  Scroll: zoom | Drag: pan | Click node: inspect", 16, getHeight() - 10);
        g2.dispose();
    }

    private void drawArrow(Graphics2D g2, int x1, int y1, int x2, int y2, int nodeRadius) {
        double angle = Math.atan2(y2 - y1, x2 - x1);
        int sx = (int) (x1 + nodeRadius * Math.cos(angle));
        int sy = (int) (y1 + nodeRadius * Math.sin(angle));
        int ex = (int) (x2 - nodeRadius * Math.cos(angle));
        int ey = (int) (y2 - nodeRadius * Math.sin(angle));
        g2.drawLine(sx, sy, ex, ey);

        int arrowSize = 9;
        int ax1 = (int) (ex - arrowSize * Math.cos(angle - Math.PI / 6));
        int ay1 = (int) (ey - arrowSize * Math.sin(angle - Math.PI / 6));
        int ax2 = (int) (ex - arrowSize * Math.cos(angle + Math.PI / 6));
        int ay2 = (int) (ey - arrowSize * Math.sin(angle + Math.PI / 6));
        g2.fillPolygon(new int[]{ex, ax1, ax2}, new int[]{ey, ay1, ay2}, 3);
    }
}
