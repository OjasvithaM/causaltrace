package com.causaltrace.model;

import java.util.Objects;

public class Dependency {
    private String id;
    private String investigationId;
    private String sourceEventId;
    private String targetEventId;
    private DependencyType dependencyType;
    private boolean confirmed;
    private double weight;
    private String label;
    private String notes;

    public Dependency() {
        this.confirmed = true;
        this.weight = 1.0;
        this.label = "";
        this.notes = "";
        this.dependencyType = DependencyType.REQUIRES;
    }

    public Dependency(String id, String investigationId, String sourceEventId, String targetEventId,
                      DependencyType dependencyType, boolean confirmed, double weight, String label, String notes) {
        this.id = id;
        this.investigationId = investigationId;
        this.sourceEventId = sourceEventId;
        this.targetEventId = targetEventId;
        this.dependencyType = dependencyType == null ? DependencyType.REQUIRES : dependencyType;
        this.confirmed = confirmed;
        this.weight = weight <= 0 ? 1.0 : weight;
        this.label = (label == null || label.isBlank()) ? this.dependencyType.getDisplayName() : label;
        this.notes = notes == null ? "" : notes;
    }

    public Dependency copy() {
        return new Dependency(id, investigationId, sourceEventId, targetEventId,
                dependencyType, confirmed, weight, label, notes);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInvestigationId() { return investigationId; }
    public void setInvestigationId(String investigationId) { this.investigationId = investigationId; }

    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }

    public String getTargetEventId() { return targetEventId; }
    public void setTargetEventId(String targetEventId) { this.targetEventId = targetEventId; }

    public DependencyType getDependencyType() { return dependencyType; }
    public void setDependencyType(DependencyType dependencyType) { this.dependencyType = dependencyType; }

    public boolean isConfirmed() { return confirmed; }
    public void setConfirmed(boolean confirmed) { this.confirmed = confirmed; }

    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    @Override
    public String toString() {
        return sourceEventId + " --[" + dependencyType + (confirmed ? ", confirmed" : ", inferred") + "]--> " + targetEventId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Dependency that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
