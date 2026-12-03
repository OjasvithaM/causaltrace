package com.causaltrace.engine;

import com.causaltrace.algorithms.Graph;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Severity;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Transparent, explainable rule-based root cause analysis engine.
 * Every finding explicitly cites evidence, flagging rationale, and labels itself
 * as a RULE_BASED_HYPOTHESIS (never claiming temporal order proves causation).
 */
public class RootCauseAnalysisEngine {

    private final EventProcessingEngine eventEngine = new EventProcessingEngine();
    private final DependencyAnalysisEngine depEngine = new DependencyAnalysisEngine();

    public List<Finding> analyze(String investigationId, List<Event> rawEvents,
                                 List<Dependency> dependencies, String focusTargetEventId) {
        List<Event> events = eventEngine.sortChronologically(rawEvents);
        List<Finding> findings = new ArrayList<>();
        if (events.isEmpty()) {
            return findings;
        }

        DependencyAnalysisEngine.GraphSummary summary = depEngine.analyze(events, dependencies);
        Graph graph = summary.graph();

        Map<String, Event> eventMap = new LinkedHashMap<>();
        for (Event e : events) {
            eventMap.put(e.getId(), e);
        }

        String resolvedTargetId = resolveFocusEventId(events, eventMap, focusTargetEventId);
        Set<String> ancestors = resolvedTargetId.isEmpty()
                ? Set.of()
                : depEngine.findContributingAncestors(graph, resolvedTargetId);

        // Rule 1: Failed, degraded, or pending prerequisite connected to target outcome
        for (String ancId : ancestors) {
            Event anc = eventMap.get(ancId);
            boolean nonNominalState = "FAILED".equalsIgnoreCase(anc != null ? anc.getComponentState() : "")
                    || "DEGRADED".equalsIgnoreCase(anc != null ? anc.getComponentState() : "")
                    || "PENDING".equalsIgnoreCase(anc != null ? anc.getComponentState() : "");
            boolean unrecoveredError = anc != null
                    && (anc.getEventType() == EventType.ERROR || anc.getEventType() == EventType.TIMEOUT)
                    && !"NOMINAL".equalsIgnoreCase(anc.getComponentState());
            if (anc != null && (anc.getSeverity().isElevated() || nonNominalState || unrecoveredError)) {
                findings.add(new Finding(
                        newId(),
                        investigationId,
                        null,
                        "Hypothesis: Upstream Prerequisite Issue in " + anc.getSourceComponent(),
                        resolvedTargetId,
                        List.of(anc.getId(), resolvedTargetId),
                        "Directed dependency path from " + anc.getId() + " (" + anc.getSeverity() + ", state="
                                + anc.getComponentState() + ") to outcome " + resolvedTargetId + ".",
                        "Upstream prerequisite event exhibited elevated severity or non-nominal component state before the downstream outcome (rule-based score, not guaranteed probability).",
                        anc.getSeverity() == Severity.CRITICAL ? 0.88 : 0.76,
                        anc.getSeverity() == Severity.CRITICAL ? "HIGH" : "MEDIUM",
                        "Inspect " + anc.getSourceComponent() + " logs and test removing or recovering " + anc.getId() + " in Counterfactual Lab.",
                        "RC01_FAILED_PREREQUISITE",
                        "RULE_BASED_HYPOTHESIS (Rule-based score; verify via counterfactual)"
                ));
            }
        }

        // Rule 6b: Unresolved / PENDING transaction or settlement outcome lacking confirmation evidence
        for (Event e : events) {
            boolean isPendingOrUnresolved = "PENDING".equalsIgnoreCase(e.getComponentState())
                    || "UNRESOLVED".equalsIgnoreCase(e.getMetadata().getOrDefault("settlement_state", ""))
                    || "MISSING".equalsIgnoreCase(e.getMetadata().getOrDefault("confirmation_evidence", ""));
            if (isPendingOrUnresolved) {
                findings.add(new Finding(
                        newId(),
                        investigationId,
                        null,
                        "Uncertain Evidence: Unresolved Outcome on " + e.getSourceComponent(),
                        e.getId(),
                        List.of(e.getId()),
                        "Event " + e.getId() + " (" + e.getName() + ") is marked state=" + e.getComponentState()
                                + " without downstream confirmation evidence.",
                        "Communication timeout or missing confirmation prevents proving final state (e.g., do not assume funds or records were modified without confirmation evidence).",
                        0.72,
                        "HIGH",
                        "Obtain external reconciliation/confirmation logs for " + e.getSourceComponent() + " before asserting final ledger state.",
                        "RC06_UNRESOLVED_OUTCOME",
                        "RULE_BASED_HYPOTHESIS (Unresolved state due to missing confirmation evidence)"
                ));
            }
        }

        // Rule 2: Cyclic dependencies blocking resolution
        for (List<String> cycle : summary.cycles()) {
            findings.add(new Finding(
                    newId(),
                    investigationId,
                    null,
                    "Hypothesis: Cyclic Resource/Service Dependency Deadlock",
                    resolvedTargetId,
                    cycle,
                    "CycleDetector identified closed loop: " + String.join(" -> ", cycle) + ".",
                    "Directed cycles prevent topological ordering and frequently indicate mutual wait or lock contention.",
                    0.91,
                    "HIGH",
                    "Break one edge in the cycle (" + String.join(" -> ", cycle) + ") inside Counterfactual Lab to verify deadlock clearance.",
                    "RC04_CYCLIC_DEPENDENCY",
                    "RULE_BASED_HYPOTHESIS (Structural graph cycle detected)"
            ));
        }

        // Rule 3: Unusual timing gaps (>= 25 seconds between consecutive events)
        for (EventProcessingEngine.TimeGap gap : eventEngine.findUnusualTimeGaps(events, 25)) {
            findings.add(new Finding(
                    newId(),
                    investigationId,
                    null,
                    "Hypothesis: Unusual Temporal Silence (" + gap.seconds() + "s gap)",
                    gap.laterEventId(),
                    List.of(gap.earlierEventId(), gap.laterEventId()),
                    "Elapsed duration between " + gap.earlierEventId() + " and " + gap.laterEventId()
                            + " is " + gap.seconds() + " seconds (threshold: 25s).",
                    "A large gap in telemetry may indicate stalled processing, dropped messages, or clock skew—not automatic causation.",
                    0.67,
                    "MEDIUM",
                    "Check component heartbeat or clock synchronization between " + gap.earlierEventId() + " and " + gap.laterEventId() + ".",
                    "RC02_TEMPORAL_GAP",
                    "RULE_BASED_HYPOTHESIS (Temporal anomaly; order alone does not prove causation)"
            ));
        }

        // Rule 4: Repeated event burst (>= 3 events from same component & type within 15 seconds)
        Map<String, List<Event>> grouped = new HashMap<>();
        for (Event e : events) {
            String key = e.getSourceComponent() + "::" + e.getEventType().name();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
        }
        for (Map.Entry<String, List<Event>> entry : grouped.entrySet()) {
            List<Event> list = entry.getValue();
            if (list.size() >= 3) {
                long spanSeconds = Duration.between(list.get(0).getTimestamp(), list.get(list.size() - 1).getTimestamp()).getSeconds();
                if (spanSeconds <= 30) {
                    List<String> ids = list.stream().map(Event::getId).toList();
                    findings.add(new Finding(
                            newId(),
                            investigationId,
                            null,
                            "Hypothesis: Repeated Event Burst on " + list.get(0).getSourceComponent(),
                            list.get(list.size() - 1).getId(),
                            ids,
                            list.size() + " consecutive " + list.get(0).getEventType() + " events occurred within " + spanSeconds + "s.",
                            "Rapid event repetition often signals retry storms, spin loops, or failing health probes.",
                            0.79,
                            "HIGH",
                            "Throttle or deduplicate retries on " + list.get(0).getSourceComponent() + " and inspect downstream saturation.",
                            "RC03_REPEATED_EVENT_BURST",
                            "RULE_BASED_HYPOTHESIS (Pattern burst observed)"
                    ));
                }
            }
        }

        // Rule 5: Missing expected prerequisite (e.g., ERROR/SERVICE_STOP without prior HEARTBEAT or DEPENDENCY_CHECK on same component)
        for (Event e : events) {
            if (e.getEventType() == EventType.ERROR || e.getEventType() == EventType.SERVICE_STOP) {
                boolean hasEarlierCheck = events.stream().anyMatch(prev ->
                        prev.getTimestamp().isBefore(e.getTimestamp())
                                && prev.getSourceComponent().equalsIgnoreCase(e.getSourceComponent())
                                && (prev.getEventType() == EventType.HEARTBEAT
                                || prev.getEventType() == EventType.DEPENDENCY_CHECK
                                || prev.getEventType() == EventType.SERVICE_START));
                if (!hasEarlierCheck) {
                    findings.add(new Finding(
                            newId(),
                            investigationId,
                            null,
                            "Hypothesis: Missing Expected Prerequisite Telemetry for " + e.getSourceComponent(),
                            e.getId(),
                            List.of(e.getId()),
                            "Event " + e.getId() + " (" + e.getEventType() + ") occurred without any prior HEARTBEAT, DEPENDENCY_CHECK, or SERVICE_START from " + e.getSourceComponent() + ".",
                            "Missing expected lifecycle events reduce observability and may indicate unmonitored startup or silent crash.",
                            0.62,
                            "LOW",
                            "Verify instrumentation/logging coverage for " + e.getSourceComponent() + " prior to " + e.getTimestamp() + ".",
                            "RC05_MISSING_EXPECTED_EVENT",
                            "RULE_BASED_HYPOTHESIS (Expected prerequisite event absent)"
                    ));
                }
            }
        }

        // Rule 6: Reverse-chronology dependency edges
        Map<String, Dependency> depMap = new LinkedHashMap<>();
        for (Dependency d : dependencies) depMap.put(d.getId(), d);
        for (String suspiciousId : summary.suspiciousEdgeIds()) {
            Dependency d = depMap.get(suspiciousId);
            if (d != null) {
                Event src = eventMap.get(d.getSourceEventId());
                Event tgt = eventMap.get(d.getTargetEventId());
                if (src != null && tgt != null && src.getTimestamp().isAfter(tgt.getTimestamp())) {
                    findings.add(new Finding(
                            newId(),
                            investigationId,
                            null,
                            "Hypothesis: Timestamp Inversion on Dependency " + d.getId(),
                            tgt.getId(),
                            List.of(src.getId(), tgt.getId()),
                            "Dependency " + src.getId() + " -> " + tgt.getId() + " has source timestamp "
                                    + src.getTimestamp() + " after target timestamp " + tgt.getTimestamp() + ".",
                            "Clock drift across distributed hosts or mis-specified dependency direction.",
                            0.74,
                            "MEDIUM",
                            "Adjust event timestamp in Counterfactual Lab or reverse dependency direction if mislabeled.",
                            "RC07_REVERSE_CHRONOLOGY_DEP",
                            "RULE_BASED_HYPOTHESIS (Temporal order contradicts edge direction)"
                    ));
                }
            }
        }

        findings.sort(Comparator.comparingDouble(Finding::getConfidenceScore).reversed());
        return findings;
    }

    private String resolveFocusEventId(List<Event> events, Map<String, Event> eventMap, String focusTargetEventId) {
        if (focusTargetEventId != null && eventMap.containsKey(focusTargetEventId)) {
            return focusTargetEventId;
        }
        return events.stream()
                .filter(e -> e.getSeverity().isElevated() || e.getEventType() == EventType.ERROR || e.getEventType() == EventType.TIMEOUT)
                .reduce((first, second) -> second)
                .map(Event::getId)
                .orElse(events.get(events.size() - 1).getId());
    }

    private String newId() {
        return "FND-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
