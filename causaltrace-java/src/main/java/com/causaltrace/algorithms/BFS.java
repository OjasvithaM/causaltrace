package com.causaltrace.algorithms;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Breadth-First Search (BFS) for level-order reachability and shortest dependency paths.
 */
public class BFS {

    public List<String> traverse(Graph graph, String startNodeId) {
        if (graph.getNode(startNodeId).isEmpty()) {
            return List.of();
        }
        List<String> order = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();

        visited.add(startNodeId);
        queue.offer(startNodeId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            order.add(current);
            for (GraphEdge edge : graph.getOutgoingEdges(current)) {
                String next = edge.getTargetId();
                if (visited.add(next)) {
                    queue.offer(next);
                }
            }
        }
        return order;
    }

    public Map<String, Integer> computeDistances(Graph graph, String startNodeId) {
        Map<String, Integer> distances = new HashMap<>();
        if (graph.getNode(startNodeId).isEmpty()) {
            return distances;
        }
        Queue<String> queue = new ArrayDeque<>();
        distances.put(startNodeId, 0);
        queue.offer(startNodeId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            int dist = distances.get(current);
            for (GraphEdge edge : graph.getOutgoingEdges(current)) {
                String next = edge.getTargetId();
                if (!distances.containsKey(next)) {
                    distances.put(next, dist + 1);
                    queue.offer(next);
                }
            }
        }
        return distances;
    }

    public List<String> findShortestPath(Graph graph, String sourceId, String targetId) {
        if (graph.getNode(sourceId).isEmpty() || graph.getNode(targetId).isEmpty()) {
            return List.of();
        }
        if (sourceId.equals(targetId)) {
            return List.of(sourceId);
        }
        Map<String, String> parent = new HashMap<>();
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();

        visited.add(sourceId);
        queue.offer(sourceId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            for (GraphEdge edge : graph.getOutgoingEdges(current)) {
                String next = edge.getTargetId();
                if (visited.add(next)) {
                    parent.put(next, current);
                    if (next.equals(targetId)) {
                        List<String> path = new ArrayList<>();
                        String step = targetId;
                        while (step != null) {
                            path.add(step);
                            step = parent.get(step);
                        }
                        Collections.reverse(path);
                        return path;
                    }
                    queue.offer(next);
                }
            }
        }
        return List.of();
    }
}
