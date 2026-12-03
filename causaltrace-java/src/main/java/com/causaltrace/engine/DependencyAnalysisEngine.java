package com.causaltrace.engine;

import com.causaltrace.algorithms.BFS;
import com.causaltrace.algorithms.CycleDetector;
import com.causaltrace.algorithms.DFS;
import com.causaltrace.algorithms.Graph;
import com.causaltrace.algorithms.GraphEdge;
import com.causaltrace.algorithms.GraphNode;
import com.causaltrace.algorithms.TopologicalSorter;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;
import com.causaltrace.model.Event;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds directed dependency graphs from investigation events and dependencies,
 * runs graph algorithms (DFS, BFS, cycle detection, topological sorting),
 * and identifies suspicious structural patterns.
 */
public class DependencyAnalysisEngine {

    public record GraphSummary(
            Graph graph,
            List<List<String>> cycles,
            TopologicalSorter.TopologicalSortResult topologicalResult,
            List<String> suspiciousEdgeIds,
            List<String> warningMessages,
            int confirmedEdgeCount,
            int inferredEdgeCount
    ) {}

    private final DFS dfs = new DFS();
    private final BFS bfs = new BFS();
    private final CycleDetector cycleDetector = new CycleDetector();
    private final TopologicalSorter topologicalSorter = new TopologicalSorter();

    public Graph buildGraph(List<Event> events, List<Dependency> dependencies) {
        Graph graph = new Graph();
        Map<String, Event> eventMap = new LinkedHashMap<>();
        for (Event e : events) {
            eventMap.put(e.getId(), e);
            graph.addNode(new GraphNode(e.getId(), e.getName(), e));
        }
        for (Dependency dep : dependencies) {
            if (eventMap.containsKey(dep.getSourceEventId()) && eventMap.containsKey(dep.getTargetEventId())) {
                graph.addEdge(new GraphEdge(
                        dep.getId(),
                        dep.getSourceEventId(),
                        dep.getTargetEventId(),
                        dep.getDependencyType(),
                        dep.isConfirmed(),
                        dep.getWeight(),
                        dep.getLabel(),
                        dep
                ));
            }
        }
        return graph;
    }

    public GraphSummary analyze(List<Event> events, List<Dependency> dependencies) {
        Graph graph = buildGraph(events, dependencies);
        List<List<String>> cycles = cycleDetector.detectCycles(graph);
        TopologicalSorter.TopologicalSortResult topo = topologicalSorter.sort(graph);

        List<String> suspiciousEdgeIds = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        int confirmedCount = 0;
        int inferredCount = 0;

        Map<String, Event> eventMap = new LinkedHashMap<>();
        for (Event e : events) {
            eventMap.put(e.getId(), e);
        }

        if (!cycles.isEmpty()) {
            warnings.add("Detected " + cycles.size() + " dependency cycle(s). Cyclic dependencies prevent linear causal ordering.");
        }

        for (Dependency dep : dependencies) {
            if (dep.isConfirmed()) confirmedCount++;
            else inferredCount++;

            Event src = eventMap.get(dep.getSourceEventId());
            Event tgt = eventMap.get(dep.getTargetEventId());
            if (src == null || tgt == null) {
                suspiciousEdgeIds.add(dep.getId());
                warnings.add("Dangling dependency " + dep.getId() + " references missing event(s).");
                continue;
            }
            if (src.getId().equals(tgt.getId())) {
                suspiciousEdgeIds.add(dep.getId());
                warnings.add("Self-loop dependency detected on event " + src.getId() + ".");
            }
            if (src.getTimestamp().isAfter(tgt.getTimestamp()) && dep.getDependencyType() != DependencyType.BLOCKS) {
                suspiciousEdgeIds.add(dep.getId());
                warnings.add("Reverse-chronology edge " + dep.getId() + ": " + src.getId()
                        + " (" + src.getTimestamp() + ") points to earlier event " + tgt.getId()
                        + " (" + tgt.getTimestamp() + ").");
            }
            for (List<String> cycle : cycles) {
                for (int i = 0; i < cycle.size() - 1; i++) {
                    if (cycle.get(i).equals(src.getId()) && cycle.get(i + 1).equals(tgt.getId())) {
                        if (!suspiciousEdgeIds.contains(dep.getId())) {
                            suspiciousEdgeIds.add(dep.getId());
                        }
                    }
                }
            }
        }

        return new GraphSummary(graph, cycles, topo, suspiciousEdgeIds, warnings, confirmedCount, inferredCount);
    }

    public List<String> runDfs(Graph graph, String startId) {
        return dfs.traverse(graph, startId);
    }

    public List<String> runBfs(Graph graph, String startId) {
        return bfs.traverse(graph, startId);
    }

    public List<String> findShortestPath(Graph graph, String sourceId, String targetId) {
        return bfs.findShortestPath(graph, sourceId, targetId);
    }

    public Set<String> findContributingAncestors(Graph graph, String targetId) {
        return dfs.findAncestors(graph, targetId);
    }

    public List<List<String>> extractDependencyChains(Graph graph, String sourceId, String targetId) {
        return dfs.findAllSimplePaths(graph, sourceId, targetId, 8);
    }

    public boolean wouldIntroduceCycle(Graph graph, String sourceId, String targetId) {
        return cycleDetector.wouldCreateCycle(graph, sourceId, targetId);
    }
}
