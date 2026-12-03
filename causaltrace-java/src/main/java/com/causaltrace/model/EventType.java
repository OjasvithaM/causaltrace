package com.causaltrace.model;

public enum EventType {
    SERVICE_START("Service Start"),
    SERVICE_STOP("Service Stop"),
    DEPENDENCY_CHECK("Dependency Check"),
    ERROR("Error"),
    TIMEOUT("Timeout"),
    RESOURCE_LOCK("Resource Lock"),
    RESOURCE_RELEASE("Resource Release"),
    STATE_CHANGE("State Change"),
    HEARTBEAT("Heartbeat"),
    CUSTOM("Custom");

    private final String displayName;

    EventType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static EventType fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("EventType cannot be blank");
        }
        String normalized = value.trim().toUpperCase().replace(' ', '_');
        for (EventType t : values()) {
            if (t.name().equals(normalized) || t.displayName.equalsIgnoreCase(value.trim())) {
                return t;
            }
        }
        throw new IllegalArgumentException("Unknown event type: " + value);
    }
}
