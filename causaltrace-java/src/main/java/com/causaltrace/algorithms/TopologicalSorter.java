package com.causaltrace.algorithms;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Kahn's topological sorter with deterministic PriorityQueue tie-breaking.
 * When cycles exist, explains explicitly why a complete linear ordering cannot be produced.
 */
public class TopologicalSorter {

    public record TopologicalSortResult(
            boolean acyclic,
            List<String> orderedNodeIds,
            List<String> blockedNodeIds,
            String explanation
    ) {}

    public TopologicalSortResult sort(Graph graph) {
        Map<String, Integer> inDegree = new HashMap<>();
        for (GraphNode node : graph.getNodes()) {
            inDegree.put(node.getId(), 0);
        }
        for (GraphEdge edge : graph.getAllEdges()) {
            inDegree.merge(edge.getTargetId(), 1, Integer::sum);
        }

        PriorityQueue<String> zeroInDegree = new PriorityQueue<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                zeroInDegree.offer(entry.getKey());
            }
        }

        List<String> ordered = new ArrayList<>();
        while (!zeroInDegree.isEmpty()) {
            String current = zeroInDegree.poll();
            ordered.add(current);
            for (GraphEdge edge : graph.getOutgoingEdges(current)) {
                String next = edge.getTargetId();
                int updated = inDegree.get(next) - 1;
                inDegree.put(next, updated);
                if (updated == 0) {
                    zeroInDegree.offer(next);
                }
            }
        }

        if (ordered.size() == graph.getNodeCount()) {
            return new TopologicalSortResult(
                    true,
                    ordered,
                    List.of(),
                    "Graph is a valid Directed Acyclic Graph (DAG). Complete topological ordering computed for "
                            + ordered.size() + " event nodes."
            );
        }

        List<String> blocked = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() > 0) {
                blocked.add(entry.getKey());
            }
        }

        String explanation = String.format(
                "Topological sorting cannot produce a complete ordering because %d node(s) (%s) belong to or depend on "
                        + "a directed cycle where every node maintains in-degree > 0. Break at least one cyclic dependency edge "
                        + "to restore acyclic ordering.",
                blocked.size(),
                String.join(", ", blocked)
        );
        return new TopologicalSortResult(false, ordered, blocked, explanation);
    }
}
