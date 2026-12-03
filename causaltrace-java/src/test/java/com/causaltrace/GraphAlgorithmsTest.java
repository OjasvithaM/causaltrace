package com.causaltrace;

import com.causaltrace.algorithms.BFS;
import com.causaltrace.algorithms.CycleDetector;
import com.causaltrace.algorithms.DFS;
import com.causaltrace.algorithms.Graph;
import com.causaltrace.algorithms.TopologicalSorter;
import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.service.SampleScenarioFactory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GraphAlgorithmsTest {

    private final DependencyAnalysisEngine analysisEngine = new DependencyAnalysisEngine();
    private final DFS dfs = new DFS();
    private final BFS bfs = new BFS();
    private final CycleDetector cycleDetector = new CycleDetector();
    private final TopologicalSorter topoSorter = new TopologicalSorter();

    @Test
    void traversesAcyclicEducationAttendanceScenarioWithDfsBfsAndTopologicalSort() {
        var bundle = SampleScenarioFactory.createScenario2EducationAttendanceNotUpdated();
        Graph graph = analysisEngine.buildGraph(bundle.events(), bundle.dependencies());

        List<String> dfsOrder = dfs.traverse(graph, "EVT-EDU-01");
        List<String> bfsOrder = bfs.traverse(graph, "EVT-EDU-01");
        List<String> shortest = bfs.findShortestPath(graph, "EVT-EDU-01", "EVT-EDU-05");

        assertTrue(dfsOrder.contains("EVT-EDU-05"));
        assertTrue(bfsOrder.contains("EVT-EDU-05"));
        assertFalse(shortest.isEmpty());
        assertEquals("EVT-EDU-01", shortest.get(0));
        assertEquals("EVT-EDU-05", shortest.get(shortest.size() - 1));

        assertFalse(cycleDetector.hasCycle(graph));
        TopologicalSorter.TopologicalSortResult topo = topoSorter.sort(graph);
        assertTrue(topo.acyclic());
        assertEquals(bundle.events().size(), topo.orderedNodeIds().size());
    }

    @Test
    void detectsCycleInCyclicFixtureAndExplainsBlockedTopologicalSort() {
        var bundle = SampleScenarioFactory.createScenarioBResourceCycle();
        Graph graph = analysisEngine.buildGraph(bundle.events(), bundle.dependencies());

        List<List<String>> cycles = cycleDetector.detectCycles(graph);
        assertFalse(cycles.isEmpty());
        assertTrue(cycleDetector.hasCycle(graph));

        TopologicalSorter.TopologicalSortResult topo = topoSorter.sort(graph);
        assertFalse(topo.acyclic());
        assertFalse(topo.blockedNodeIds().isEmpty());
        assertTrue(topo.explanation().toLowerCase().contains("cycle"));
    }
}
