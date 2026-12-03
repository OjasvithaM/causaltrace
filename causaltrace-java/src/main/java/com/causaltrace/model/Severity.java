package com.causaltrace.model;

public enum Severity {
    INFO(1, "Info"),
    LOW(2, "Low"),
    MEDIUM(3, "Medium"),
    HIGH(4, "High"),
    CRITICAL(5, "Critical");

    private final int rank;
    private final String displayName;

    Severity(int rank, String displayName) {
        this.rank = rank;
        this.displayName = displayName;
    }

    public int getRank() {
        return rank;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isElevated() {
        return rank >= HIGH.rank;
    }

    public static Severity fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Severity cannot be blank");
        }
        String normalized = value.trim().toUpperCase();
        for (Severity s : values()) {
            if (s.name().equals(normalized) || s.displayName.equalsIgnoreCase(normalized)) {
                return s;
            }
        }
        throw new IllegalArgumentException("Unknown severity: " + value);
    }
}
