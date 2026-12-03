package com.causaltrace.model;

public class SimulationChange {
    private String id;
    private String simulationRunId;
    private String changeType;
    private String targetId;
    private String fieldName;
    private String oldValue;
    private String newValue;
    private String summary;

    public SimulationChange() {
    }

    public SimulationChange(String id, String simulationRunId, String changeType, String targetId,
                            String fieldName, String oldValue, String newValue, String summary) {
        this.id = id;
        this.simulationRunId = simulationRunId;
        this.changeType = changeType;
        this.targetId = targetId;
        this.fieldName = fieldName;
        this.oldValue = oldValue == null ? "" : oldValue;
        this.newValue = newValue == null ? "" : newValue;
        this.summary = summary;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSimulationRunId() { return simulationRunId; }
    public void setSimulationRunId(String simulationRunId) { this.simulationRunId = simulationRunId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }

    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
}
