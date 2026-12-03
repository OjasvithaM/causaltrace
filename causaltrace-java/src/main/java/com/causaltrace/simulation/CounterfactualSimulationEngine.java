package com.causaltrace.simulation;

import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.engine.EventProcessingEngine;
import com.causaltrace.engine.RootCauseAnalysisEngine;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;
import com.causaltrace.model.Event;
import com.causaltrace.model.ExperimentLog;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Severity;
import com.causaltrace.model.SimulationChange;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.util.JsonUtil;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Controlled counterfactual simulation engine.
 * Applies explicit perturbations (remove event, shift timestamp, alter severity,
 * modify dependencies, change component state) on an isolated scenario copy,
 * recomputes graph & rule-based findings, and builds a full comparison + replay trace.
 */
public class CounterfactualSimulationEngine {

    private final EventProcessingEngine eventEngine = new EventProcessingEngine();
    private final DependencyAnalysisEngine dependencyEngine = new DependencyAnalysisEngine();
    private final RootCauseAnalysisEngine rcaEngine = new RootCauseAnalysisEngine();

    public CounterfactualScenario createScenario(String investigationId, List<Event> events, List<Dependency> dependencies) {
        return new CounterfactualScenario(investigationId, events, dependencies);
    }

    public void removeEvent(CounterfactualScenario scenario, String eventId) {
        Event target = scenario.getEvents().stream()
                .filter(e -> e.getId().equals(eventId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Event not found in scenario: " + eventId));

        scenario.getEvents().removeIf(e -> e.getId().equals(eventId));
        int removedDeps = 0;
        var it = scenario.getDependencies().iterator();
        while (it.hasNext()) {
            Dependency d = it.next();
            if (d.getSourceEventId().equals(eventId) || d.getTargetEventId().equals(eventId)) {
                it.remove();
                removedDeps++;
            }
        }
        scenario.getChanges().add(new SimulationChange(
                newId("CHG"), null, "REMOVE_EVENT", eventId, "event",
                target.getName(), "REMOVED",
                "Removed event " + eventId + " (" + target.getName() + ") and " + removedDeps + " linked dependency edge(s)."
        ));
    }

    public void changeEventTimestamp(CounterfactualScenario scenario, String eventId, Instant newTimestamp) {
        Event target = findEvent(scenario, eventId);
        Instant oldTs = target.getTimestamp();
        target.setTimestamp(newTimestamp);
        scenario.getChanges().add(new SimulationChange(
                newId("CHG"), null, "MODIFY_TIMESTAMP", eventId, "timestamp",
                oldTs.toString(), newTimestamp.toString(),
                "Shifted timestamp of " + eventId + " from " + oldTs + " to " + newTimestamp + "."
        ));
    }

    public void changeEventSeverity(CounterfactualScenario scenario, String eventId, Severity newSeverity) {
        Event target = findEvent(scenario, eventId);
        Severity oldSev = target.getSeverity();
        target.setSeverity(newSeverity);
        scenario.getChanges().add(new SimulationChange(
                newId("CHG"), null, "MODIFY_SEVERITY", eventId, "severity",
                oldSev.name(), newSeverity.name(),
                "Changed severity of " + eventId + " from " + oldSev + " to " + newSeverity + "."
        ));
    }

    public void changeComponentState(CounterfactualScenario scenario, String componentName, String newState) {
        int updated = 0;
        for (Event e : scenario.getEvents()) {
            if (e.getSourceComponent().equalsIgnoreCase(componentName)) {
                e.setComponentState(newState);
                if ("NOMINAL".equalsIgnoreCase(newState) && e.getSeverity().isElevated()) {
                    e.setSeverity(Severity.INFO);
                }
                updated++;
            }
        }
        scenario.getChanges().add(new SimulationChange(
                newId("CHG"), null, "CHANGE_COMPONENT_STATE", componentName, "componentState",
                "PREVIOUS", newState,
                "Set component '" + componentName + "' state to " + newState + " across " + updated + " event(s)."
        ));
    }

    public void removeDependency(CounterfactualScenario scenario, String dependencyId) {
        Dependency dep = scenario.getDependencies().stream()
                .filter(d -> d.getId().equals(dependencyId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Dependency not found: " + dependencyId));
        scenario.getDependencies().removeIf(d -> d.getId().equals(dependencyId));
        scenario.getChanges().add(new SimulationChange(
                newId("CHG"), null, "REMOVE_DEPENDENCY", dependencyId, "dependency",
                dep.getSourceEventId() + "->" + dep.getTargetEventId(), "REMOVED",
                "Removed dependency " + dependencyId + " (" + dep.getSourceEventId() + " -> " + dep.getTargetEventId() + ")."
        ));
    }

    public void addOrUpdateDependency(CounterfactualScenario scenario, String sourceEventId, String targetEventId,
                                      DependencyType type, boolean confirmed) {
        Dependency existing = scenario.getDependencies().stream()
                .filter(d -> d.getSourceEventId().equals(sourceEventId) && d.getTargetEventId().equals(targetEventId))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            String oldVal = existing.getDependencyType().name() + " (confirmed=" + existing.isConfirmed() + ")";
            existing.setDependencyType(type);
            existing.setConfirmed(confirmed);
            existing.setLabel(type.getDisplayName());
            scenario.getChanges().add(new SimulationChange(
                    newId("CHG"), null, "MODIFY_DEPENDENCY", existing.getId(), "dependencyType",
                    oldVal, type.name() + " (confirmed=" + confirmed + ")",
                    "Updated dependency " + existing.getId() + " to " + type.getDisplayName() + "."
            ));
        } else {
            String depId = newId("DEP");
            scenario.getDependencies().add(new Dependency(
                    depId, scenario.getInvestigationId(), sourceEventId, targetEventId,
                    type, confirmed, 1.0, type.getDisplayName(), "Counterfactual edge"
            ));
            scenario.getChanges().add(new SimulationChange(
                    newId("CHG"), null, "ADD_DEPENDENCY", depId, "dependency",
                    "NONE", sourceEventId + "->" + targetEventId,
                    "Added counterfactual dependency " + sourceEventId + " -> " + targetEventId + " (" + type.getDisplayName() + ")."
            ));
        }
    }

    public ComparisonReport runComparison(String investigationId,
                                            List<Event> originalEvents,
                                            List<Dependency> originalDependencies,
                                            CounterfactualScenario modifiedScenario,
                                            String focusTargetEventId) {
        List<Event> origSorted = eventEngine.sortChronologically(originalEvents);
        List<Event> modSorted = eventEngine.sortChronologically(modifiedScenario.getEvents());

        DependencyAnalysisEngine.GraphSummary origGraph = dependencyEngine.analyze(origSorted, originalDependencies);
        DependencyAnalysisEngine.GraphSummary modGraph = dependencyEngine.analyze(modSorted, modifiedScenario.getDependencies());

        List<Finding> origFindings = rcaEngine.analyze(investigationId, origSorted, originalDependencies, focusTargetEventId);
        List<Finding> modFindings = rcaEngine.analyze(investigationId, modSorted, modifiedScenario.getDependencies(), focusTargetEventId);

        Set<String> modSignatures = modFindings.stream().map(this::findingSignature).collect(Collectors.toSet());
        Set<String> origSignatures = origFindings.stream().map(this::findingSignature).collect(Collectors.toSet());

        List<Finding> resolved = origFindings.stream()
                .filter(f -> !modSignatures.contains(findingSignature(f)))
                .toList();
        List<Finding> newlyIntroduced = modFindings.stream()
                .filter(f -> !origSignatures.contains(findingSignature(f)))
                .toList();

        String origOutcome = summarizeOutcome(origSorted, origGraph, origFindings);
        String modOutcome = summarizeOutcome(modSorted, modGraph, modFindings);

        List<ComparisonReport.ReplayStep> steps = buildReplaySteps(origFindings, modFindings, resolved, newlyIntroduced, modifiedScenario);

        return new ComparisonReport(
                origSorted,
                modSorted,
                originalDependencies,
                modifiedScenario.getDependencies(),
                origGraph,
                modGraph,
                origFindings,
                modFindings,
                resolved,
                newlyIntroduced,
                new ArrayList<>(modifiedScenario.getChanges()),
                origOutcome,
                modOutcome,
                steps
        );
    }

    public SimulationRun createSimulationRunRecord(String investigationId, String name, String hypothesisNote, ComparisonReport report) {
        SimulationRun run = new SimulationRun();
        run.setId(newId("SIM"));
        run.setInvestigationId(investigationId);
        run.setName(name);
        run.setHypothesisNote(hypothesisNote == null ? "" : hypothesisNote);
        run.setCreatedAt(Instant.now());
        run.setOriginalOutcomeSummary(report.getOriginalOutcomeSummary());
        run.setModifiedOutcomeSummary(report.getModifiedOutcomeSummary());
        run.setFindingsSnapshot(JsonUtil.toJson(report.getModifiedFindings()));
        run.setEventCountBefore(report.getOriginalEvents().size());
        run.setEventCountAfter(report.getModifiedEvents().size());
        run.setDependencyCountBefore(report.getOriginalDependencies().size());
        run.setDependencyCountAfter(report.getModifiedDependencies().size());

        List<SimulationChange> changes = new ArrayList<>();
        for (SimulationChange c : report.getChanges()) {
            changes.add(new SimulationChange(
                    c.getId() != null ? c.getId() : newId("CHG"),
                    run.getId(),
                    c.getChangeType(),
                    c.getTargetId(),
                    c.getFieldName(),
                    c.getOldValue(),
                    c.getNewValue(),
                    c.getSummary()
            ));
        }
        run.setChanges(changes);

        List<ExperimentLog> logs = new ArrayList<>();
        logs.add(new ExperimentLog(newId("LOG"), run.getId(), "INFO",
                "Started controlled counterfactual simulation '" + name + "' with " + changes.size() + " perturbation(s).", Instant.now()));
        logs.add(new ExperimentLog(newId("LOG"), run.getId(), "INFO",
                "Original findings: " + report.getOriginalFindings().size() + " | Modified findings: " + report.getModifiedFindings().size()
                        + " | Resolved: " + report.getResolvedFindings().size() + " | New: " + report.getNewFindings().size(),
                Instant.now()));
        run.setLogs(logs);
        return run;
    }

    private String summarizeOutcome(List<Event> events, DependencyAnalysisEngine.GraphSummary graphSummary, List<Finding> findings) {
        long elevated = events.stream().filter(e -> e.getSeverity().isElevated()).count();
        boolean hasCycle = !graphSummary.cycles().isEmpty();
        return String.format("Events=%d, High/Critical=%d, Cycles=%d, DAG=%s, Hypotheses=%d",
                events.size(), elevated, graphSummary.cycles().size(),
                hasCycle ? "NO" : "YES", findings.size());
    }

    private List<ComparisonReport.ReplayStep> buildReplaySteps(List<Finding> orig, List<Finding> mod,
                                                               List<Finding> resolved, List<Finding> added,
                                                               CounterfactualScenario scenario) {
        List<ComparisonReport.ReplayStep> steps = new ArrayList<>();
        steps.add(new ComparisonReport.ReplayStep(1, "Baseline Snapshot",
                "Evaluated original investigation with " + orig.size() + " rule-based hypothesis finding(s).",
                orig.size(), "ORIGINAL"));
        int idx = 2;
        for (SimulationChange ch : scenario.getChanges()) {
            steps.add(new ComparisonReport.ReplayStep(idx++, "Perturbation Applied",
                    ch.getSummary(), orig.size(), "MODIFIED"));
        }
        steps.add(new ComparisonReport.ReplayStep(idx++, "Graph & Chronology Recalculation",
                "Rebuilt directed dependency graph, ran CycleDetector & TopologicalSorter on modified events.",
                mod.size(), "RECOMPUTED"));
        steps.add(new ComparisonReport.ReplayStep(idx, "Counterfactual Outcome Comparison",
                "Resolved " + resolved.size() + " original hypothesis(es); introduced " + added.size() + " new hypothesis(es).",
                mod.size(), resolved.size() > added.size() ? "IMPROVED" : "CHANGED"));
        return steps;
    }

    private Event findEvent(CounterfactualScenario scenario, String eventId) {
        return scenario.getEvents().stream()
                .filter(e -> e.getId().equals(eventId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Event not found in scenario: " + eventId));
    }

    private String findingSignature(Finding f) {
        return f.getRuleCode() + "::" + f.getTitle() + "::" + f.getTargetEventId();
    }

    private String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
