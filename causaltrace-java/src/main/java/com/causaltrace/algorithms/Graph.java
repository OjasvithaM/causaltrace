package com.causaltrace.algorithms;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Directed weighted graph supporting adjacency-list traversal, predecessor lookup,
 * and subgraph filtering.
 */
public class Graph {
    private final Map<String, GraphNode> nodes = new LinkedHashMap<>();
    private final Map<String, List<GraphEdge>> outgoing = new LinkedHashMap<>();
    private final Map<String, List<GraphEdge>> incoming = new LinkedHashMap<>();

    public void addNode(GraphNode node) {
        nodes.put(node.getId(), node);
        outgoing.computeIfAbsent(node.getId(), k -> new ArrayList<>());
        incoming.computeIfAbsent(node.getId(), k -> new ArrayList<>());
    }

    public void addEdge(GraphEdge edge) {
        if (!nodes.containsKey(edge.getSourceId()) || !nodes.containsKey(edge.getTargetId())) {
            throw new IllegalArgumentException(
                    "Both source (" + edge.getSourceId() + ") and target (" + edge.getTargetId() + ") nodes must exist in graph");
        }
        outgoing.get(edge.getSourceId()).add(edge);
        incoming.get(edge.getTargetId()).add(edge);
    }

    public Optional<GraphNode> getNode(String id) {
        return Optional.ofNullable(nodes.get(id));
    }

    public Collection<GraphNode> getNodes() {
        return Collections.unmodifiableCollection(nodes.values());
    }

    public List<GraphEdge> getOutgoingEdges(String nodeId) {
        return outgoing.getOrDefault(nodeId, List.of());
    }

    public List<GraphEdge> getIncomingEdges(String nodeId) {
        return incoming.getOrDefault(nodeId, List.of());
    }

    public List<GraphEdge> getAllEdges() {
        List<GraphEdge> all = new ArrayList<>();
        for (List<GraphEdge> edges : outgoing.values()) {
            all.addAll(edges);
        }
        return all;
    }

    public List<GraphNode> getPredecessors(String nodeId) {
        List<GraphNode> preds = new ArrayList<>();
        for (GraphEdge e : getIncomingEdges(nodeId)) {
            GraphNode node = nodes.get(e.getSourceId());
            if (node != null) {
                preds.add(node);
            }
        }
        return preds;
    }

    public List<GraphNode> getSuccessors(String nodeId) {
        List<GraphNode> succs = new ArrayList<>();
        for (GraphEdge e : getOutgoingEdges(nodeId)) {
            GraphNode node = nodes.get(e.getTargetId());
            if (node != null) {
                succs.add(node);
            }
        }
        return succs;
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public int getEdgeCount() {
        int sum = 0;
        for (List<GraphEdge> list : outgoing.values()) {
            sum += list.size();
        }
        return sum;
    }
}
