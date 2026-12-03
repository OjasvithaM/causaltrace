package com.causaltrace.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class Event {
    private String id;
    private String investigationId;
    private String name;
    private EventType eventType;
    private String description;
    private Instant timestamp;
    private String sourceComponent;
    private Severity severity;
    private String processId;
    private List<String> relatedEventIds;
    private Map<String, String> metadata;
    private String componentState;

    public Event() {
        this.relatedEventIds = new ArrayList<>();
        this.metadata = new LinkedHashMap<>();
        this.componentState = "NOMINAL";
        this.severity = Severity.INFO;
        this.eventType = EventType.CUSTOM;
    }

    public Event(String id, String investigationId, String name, EventType eventType,
                 String description, Instant timestamp, String sourceComponent, Severity severity,
                 String processId, List<String> relatedEventIds, Map<String, String> metadata,
                 String componentState) {
        this.id = id;
        this.investigationId = investigationId;
        this.name = name;
        this.eventType = eventType == null ? EventType.CUSTOM : eventType;
        this.description = description == null ? "" : description;
        this.timestamp = timestamp;
        this.sourceComponent = sourceComponent;
        this.severity = severity == null ? Severity.INFO : severity;
        this.processId = processId == null ? "" : processId;
        this.relatedEventIds = relatedEventIds == null ? new ArrayList<>() : new ArrayList<>(relatedEventIds);
        this.metadata = metadata == null ? new LinkedHashMap<>() : new LinkedHashMap<>(metadata);
        this.componentState = (componentState == null || componentState.isBlank()) ? "NOMINAL" : componentState;
    }

    public Event copy() {
        return new Event(
                id, investigationId, name, eventType, description, timestamp,
                sourceComponent, severity, processId, relatedEventIds, metadata, componentState
        );
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInvestigationId() { return investigationId; }
    public void setInvestigationId(String investigationId) { this.investigationId = investigationId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public EventType getEventType() { return eventType; }
    public void setEventType(EventType eventType) { this.eventType = eventType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public String getSourceComponent() { return sourceComponent; }
    public void setSourceComponent(String sourceComponent) { this.sourceComponent = sourceComponent; }

    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }

    public String getProcessId() { return processId; }
    public void setProcessId(String processId) { this.processId = processId; }

    public List<String> getRelatedEventIds() { return relatedEventIds; }
    public void setRelatedEventIds(List<String> relatedEventIds) {
        this.relatedEventIds = relatedEventIds == null ? new ArrayList<>() : new ArrayList<>(relatedEventIds);
    }

    public Map<String, String> getMetadata() { return metadata; }
    public void setMetadata(Map<String, String> metadata) {
        this.metadata = metadata == null ? new LinkedHashMap<>() : new LinkedHashMap<>(metadata);
    }

    public String getComponentState() { return componentState; }
    public void setComponentState(String componentState) {
        this.componentState = (componentState == null || componentState.isBlank()) ? "NOMINAL" : componentState;
    }

    @Override
    public String toString() {
        return "[" + id + "] " + name + " (" + severity + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Event event)) return false;
        return Objects.equals(id, event.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
