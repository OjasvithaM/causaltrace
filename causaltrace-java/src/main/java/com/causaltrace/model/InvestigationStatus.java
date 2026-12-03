package com.causaltrace.model;

public enum InvestigationStatus {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    ANALYZED("Analyzed"),
    CLOSED("Closed");

    private final String displayName;

    InvestigationStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static InvestigationStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return OPEN;
        }
        String normalized = value.trim().toUpperCase().replace(' ', '_');
        for (InvestigationStatus st : values()) {
            if (st.name().equals(normalized) || st.displayName.equalsIgnoreCase(value.trim())) {
                return st;
            }
        }
        return OPEN;
    }
}
