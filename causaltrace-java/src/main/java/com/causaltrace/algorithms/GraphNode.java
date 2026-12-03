package com.causaltrace.algorithms;

import com.causaltrace.model.Event;

import java.util.Objects;

public class GraphNode {
    private final String id;
    private final String label;
    private final Event event;

    public GraphNode(String id, String label, Event event) {
        this.id = id;
        this.label = label;
        this.event = event;
    }

    public String getId() { return id; }
    public String getLabel() { return label; }
    public Event getEvent() { return event; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GraphNode that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return id + " (" + label + ")";
    }
}
