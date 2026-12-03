package com.causaltrace.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class SimulationRun {
    private String id;
    private String investigationId;
    private String name;
    private String hypothesisNote;
    private Instant createdAt;
    private String originalOutcomeSummary;
    private String modifiedOutcomeSummary;
    private String findingsSnapshot;
    private int eventCountBefore;
    private int eventCountAfter;
    private int dependencyCountBefore;
    private int dependencyCountAfter;
    private List<SimulationChange> changes = new ArrayList<>();
    private List<ExperimentLog> logs = new ArrayList<>();

    public SimulationRun() {
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInvestigationId() { return investigationId; }
    public void setInvestigationId(String investigationId) { this.investigationId = investigationId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getHypothesisNote() { return hypothesisNote; }
    public void setHypothesisNote(String hypothesisNote) { this.hypothesisNote = hypothesisNote; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public String getOriginalOutcomeSummary() { return originalOutcomeSummary; }
    public void setOriginalOutcomeSummary(String originalOutcomeSummary) { this.originalOutcomeSummary = originalOutcomeSummary; }

    public String getModifiedOutcomeSummary() { return modifiedOutcomeSummary; }
    public void setModifiedOutcomeSummary(String modifiedOutcomeSummary) { this.modifiedOutcomeSummary = modifiedOutcomeSummary; }

    public String getFindingsSnapshot() { return findingsSnapshot; }
    public void setFindingsSnapshot(String findingsSnapshot) { this.findingsSnapshot = findingsSnapshot; }

    public int getEventCountBefore() { return eventCountBefore; }
    public void setEventCountBefore(int eventCountBefore) { this.eventCountBefore = eventCountBefore; }

    public int getEventCountAfter() { return eventCountAfter; }
    public void setEventCountAfter(int eventCountAfter) { this.eventCountAfter = eventCountAfter; }

    public int getDependencyCountBefore() { return dependencyCountBefore; }
    public void setDependencyCountBefore(int dependencyCountBefore) { this.dependencyCountBefore = dependencyCountBefore; }

    public int getDependencyCountAfter() { return dependencyCountAfter; }
    public void setDependencyCountAfter(int dependencyCountAfter) { this.dependencyCountAfter = dependencyCountAfter; }

    public List<SimulationChange> getChanges() { return changes; }
    public void setChanges(List<SimulationChange> changes) {
        this.changes = changes == null ? new ArrayList<>() : new ArrayList<>(changes);
    }

    public List<ExperimentLog> getLogs() { return logs; }
    public void setLogs(List<ExperimentLog> logs) {
        this.logs = logs == null ? new ArrayList<>() : new ArrayList<>(logs);
    }
}
