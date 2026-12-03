package com.causaltrace.model;

import java.time.Instant;

public class ExperimentLog {
    private String id;
    private String simulationRunId;
    private String level;
    private String message;
    private Instant loggedAt;

    public ExperimentLog() {
        this.loggedAt = Instant.now();
    }

    public ExperimentLog(String id, String simulationRunId, String level, String message, Instant loggedAt) {
        this.id = id;
        this.simulationRunId = simulationRunId;
        this.level = level;
        this.message = message;
        this.loggedAt = loggedAt == null ? Instant.now() : loggedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSimulationRunId() { return simulationRunId; }
    public void setSimulationRunId(String simulationRunId) { this.simulationRunId = simulationRunId; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Instant getLoggedAt() { return loggedAt; }
    public void setLoggedAt(Instant loggedAt) { this.loggedAt = loggedAt; }
}
