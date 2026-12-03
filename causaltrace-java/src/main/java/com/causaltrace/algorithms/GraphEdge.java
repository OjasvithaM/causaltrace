package com.causaltrace.algorithms;

import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;

import java.util.Objects;

public class GraphEdge {
    private final String id;
    private final String sourceId;
    private final String targetId;
    private final DependencyType type;
    private final boolean confirmed;
    private final double weight;
    private final String label;
    private final Dependency dependency;

    public GraphEdge(String id, String sourceId, String targetId, DependencyType type,
                     boolean confirmed, double weight, String label, Dependency dependency) {
        this.id = id;
        this.sourceId = sourceId;
        this.targetId = targetId;
        this.type = type;
        this.confirmed = confirmed;
        this.weight = weight;
        this.label = label;
        this.dependency = dependency;
    }

    public String getId() { return id; }
    public String getSourceId() { return sourceId; }
    public String getTargetId() { return targetId; }
    public DependencyType getType() { return type; }
    public boolean isConfirmed() { return confirmed; }
    public double getWeight() { return weight; }
    public String getLabel() { return label; }
    public Dependency getDependency() { return dependency; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GraphEdge that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
