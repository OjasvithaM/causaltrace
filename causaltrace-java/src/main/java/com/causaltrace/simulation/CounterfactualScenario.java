package com.causaltrace.simulation;

import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.SimulationChange;

import java.util.ArrayList;
import java.util.List;

/**
 * Isolated mutable working copy of an investigation's events and dependencies
 * used during counterfactual experimentation without mutating the original investigation.
 */
public class CounterfactualScenario {
    private final String investigationId;
    private final List<Event> events = new ArrayList<>();
    private final List<Dependency> dependencies = new ArrayList<>();
    private final List<SimulationChange> changes = new ArrayList<>();

    public CounterfactualScenario(String investigationId, List<Event> originalEvents, List<Dependency> originalDependencies) {
        this.investigationId = investigationId;
        for (Event e : originalEvents) {
            this.events.add(e.copy());
        }
        for (Dependency d : originalDependencies) {
            this.dependencies.add(d.copy());
        }
    }

    public String getInvestigationId() { return investigationId; }
    public List<Event> getEvents() { return events; }
    public List<Dependency> getDependencies() { return dependencies; }
    public List<SimulationChange> getChanges() { return changes; }
}
