package com.causaltrace.algorithms;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Stack;

/**
 * Depth-First Search (DFS) for reachability, traversal order, and dependency-chain extraction.
 */
public class DFS {

    public List<String> traverse(Graph graph, String startNodeId) {
        if (graph.getNode(startNodeId).isEmpty()) {
            return List.of();
        }
        List<String> order = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Stack<String> stack = new Stack<>();
        stack.push(startNodeId);

        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (!visited.add(current)) {
                continue;
            }
            order.add(current);
            List<GraphEdge> edges = new ArrayList<>(graph.getOutgoingEdges(current));
            Collections.reverse(edges);
            for (GraphEdge edge : edges) {
                if (!visited.contains(edge.getTargetId())) {
                    stack.push(edge.getTargetId());
                }
            }
        }
        return order;
    }

    public Set<String> findAncestors(Graph graph, String targetNodeId) {
        if (graph.getNode(targetNodeId).isEmpty()) {
            return Set.of();
        }
        Set<String> ancestors = new LinkedHashSet<>();
        Stack<String> stack = new Stack<>();
        stack.push(targetNodeId);

        while (!stack.isEmpty()) {
            String current = stack.pop();
            for (GraphEdge edge : graph.getIncomingEdges(current)) {
                String src = edge.getSourceId();
                if (ancestors.add(src)) {
                    stack.push(src);
                }
            }
        }
        return ancestors;
    }

    public List<List<String>> findAllSimplePaths(Graph graph, String sourceId, String targetId, int maxDepth) {
        List<List<String>> results = new ArrayList<>();
        if (graph.getNode(sourceId).isEmpty() || graph.getNode(targetId).isEmpty()) {
            return results;
        }
        List<String> path = new ArrayList<>();
        Set<String> onPath = new HashSet<>();
        dfsPaths(graph, sourceId, targetId, maxDepth, path, onPath, results);
        return results;
    }

    private void dfsPaths(Graph graph, String current, String target, int maxDepth,
                          List<String> path, Set<String> onPath, List<List<String>> results) {
        if (path.size() > maxDepth) {
            return;
        }
        path.add(current);
        onPath.add(current);

        if (current.equals(target) && path.size() >= 1) {
            results.add(new ArrayList<>(path));
        } else {
            for (GraphEdge edge : graph.getOutgoingEdges(current)) {
                String next = edge.getTargetId();
                if (!onPath.contains(next)) {
                    dfsPaths(graph, next, target, maxDepth, path, onPath, results);
                }
            }
        }

        path.remove(path.size() - 1);
        onPath.remove(current);
    }
}
