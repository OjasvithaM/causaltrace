package com.causaltrace.simulation;

import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.SimulationChange;

import java.util.List;

public class ComparisonReport {
    public record ReplayStep(int stepNumber, String phase, String description, int activeFindings, String status) {}

    private final List<Event> originalEvents;
    private final List<Event> modifiedEvents;
    private final List<Dependency> originalDependencies;
    private final List<Dependency> modifiedDependencies;
    private final DependencyAnalysisEngine.GraphSummary originalGraphSummary;
    private final DependencyAnalysisEngine.GraphSummary modifiedGraphSummary;
    private final List<Finding> originalFindings;
    private final List<Finding> modifiedFindings;
    private final List<Finding> resolvedFindings;
    private final List<Finding> newFindings;
    private final List<SimulationChange> changes;
    private final String originalOutcomeSummary;
    private final String modifiedOutcomeSummary;
    private final List<ReplayStep> replaySteps;

    public ComparisonReport(
            List<Event> originalEvents,
            List<Event> modifiedEvents,
            List<Dependency> originalDependencies,
            List<Dependency> modifiedDependencies,
            DependencyAnalysisEngine.GraphSummary originalGraphSummary,
            DependencyAnalysisEngine.GraphSummary modifiedGraphSummary,
            List<Finding> originalFindings,
            List<Finding> modifiedFindings,
            List<Finding> resolvedFindings,
            List<Finding> newFindings,
            List<SimulationChange> changes,
            String originalOutcomeSummary,
            String modifiedOutcomeSummary,
            List<ReplayStep> replaySteps) {
        this.originalEvents = originalEvents;
        this.modifiedEvents = modifiedEvents;
        this.originalDependencies = originalDependencies;
        this.modifiedDependencies = modifiedDependencies;
        this.originalGraphSummary = originalGraphSummary;
        this.modifiedGraphSummary = modifiedGraphSummary;
        this.originalFindings = originalFindings;
        this.modifiedFindings = modifiedFindings;
        this.resolvedFindings = resolvedFindings;
        this.newFindings = newFindings;
        this.changes = changes;
        this.originalOutcomeSummary = originalOutcomeSummary;
        this.modifiedOutcomeSummary = modifiedOutcomeSummary;
        this.replaySteps = replaySteps;
    }

    public List<Event> getOriginalEvents() { return originalEvents; }
    public List<Event> getModifiedEvents() { return modifiedEvents; }
    public List<Dependency> getOriginalDependencies() { return originalDependencies; }
    public List<Dependency> getModifiedDependencies() { return modifiedDependencies; }
    public DependencyAnalysisEngine.GraphSummary getOriginalGraphSummary() { return originalGraphSummary; }
    public DependencyAnalysisEngine.GraphSummary getModifiedGraphSummary() { return modifiedGraphSummary; }
    public List<Finding> getOriginalFindings() { return originalFindings; }
    public List<Finding> getModifiedFindings() { return modifiedFindings; }
    public List<Finding> getResolvedFindings() { return resolvedFindings; }
    public List<Finding> getNewFindings() { return newFindings; }
    public List<SimulationChange> getChanges() { return changes; }
    public String getOriginalOutcomeSummary() { return originalOutcomeSummary; }
    public String getModifiedOutcomeSummary() { return modifiedOutcomeSummary; }
    public List<ReplayStep> getReplaySteps() { return replaySteps; }
}
