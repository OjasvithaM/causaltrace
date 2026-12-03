package com.causaltrace.algorithms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 3-color DFS cycle detector that identifies directed cycles and extracts canonical cycle paths.
 */
public class CycleDetector {
    private enum Color { WHITE, GRAY, BLACK }

    public List<List<String>> detectCycles(Graph graph) {
        Map<String, Color> colors = new HashMap<>();
        for (GraphNode node : graph.getNodes()) {
            colors.put(node.getId(), Color.WHITE);
        }

        List<List<String>> cycles = new ArrayList<>();
        Set<String> seenCycleSignatures = new HashSet<>();
        List<String> stack = new ArrayList<>();

        for (GraphNode node : graph.getNodes()) {
            if (colors.get(node.getId()) == Color.WHITE) {
                dfs(graph, node.getId(), colors, stack, cycles, seenCycleSignatures);
            }
        }
        return cycles;
    }

    public boolean hasCycle(Graph graph) {
        return !detectCycles(graph).isEmpty();
    }

    public boolean wouldCreateCycle(Graph graph, String sourceId, String targetId) {
        if (sourceId.equals(targetId)) {
            return true;
        }
        DFS dfs = new DFS();
        return dfs.traverse(graph, targetId).contains(sourceId);
    }

    private void dfs(Graph graph, String current, Map<String, Color> colors,
                     List<String> stack, List<List<String>> cycles, Set<String> seenSignatures) {
        colors.put(current, Color.GRAY);
        stack.add(current);

        for (GraphEdge edge : graph.getOutgoingEdges(current)) {
            String next = edge.getTargetId();
            Color nextColor = colors.getOrDefault(next, Color.WHITE);
            if (nextColor == Color.GRAY) {
                int startIdx = stack.indexOf(next);
                if (startIdx >= 0) {
                    List<String> cycle = new ArrayList<>(stack.subList(startIdx, stack.size()));
                    cycle.add(next);
                    String signature = canonicalSignature(cycle);
                    if (seenSignatures.add(signature)) {
                        cycles.add(cycle);
                    }
                }
            } else if (nextColor == Color.WHITE) {
                dfs(graph, next, colors, stack, cycles, seenSignatures);
            }
        }

        stack.remove(stack.size() - 1);
        colors.put(current, Color.BLACK);
    }

    private String canonicalSignature(List<String> cycle) {
        if (cycle.size() <= 1) {
            return String.join("->", cycle);
        }
        List<String> ring = cycle.subList(0, cycle.size() - 1);
        int minIdx = 0;
        for (int i = 1; i < ring.size(); i++) {
            if (ring.get(i).compareTo(ring.get(minIdx)) < 0) {
                minIdx = i;
            }
        }
        List<String> rotated = new ArrayList<>();
        for (int i = 0; i < ring.size(); i++) {
            rotated.add(ring.get((minIdx + i) % ring.size()));
        }
        return String.join("->", rotated);
    }
}
