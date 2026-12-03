package com.causaltrace.model;

public enum DependencyType {
    REQUIRES("Requires"),
    TRIGGERS("Triggers"),
    BLOCKS("Blocks"),
    PRECEDES("Precedes"),
    INFERRED_CORRELATION("Inferred Correlation");

    private final String displayName;

    DependencyType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static DependencyType fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("DependencyType cannot be blank");
        }
        String normalized = value.trim().toUpperCase().replace(' ', '_');
        for (DependencyType dt : values()) {
            if (dt.name().equals(normalized) || dt.displayName.equalsIgnoreCase(value.trim())) {
                return dt;
            }
        }
        throw new IllegalArgumentException("Unknown dependency type: " + value);
    }
}
