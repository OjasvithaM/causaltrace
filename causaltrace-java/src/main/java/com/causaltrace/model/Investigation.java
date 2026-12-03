package com.causaltrace.model;

import java.time.Instant;
import java.util.Objects;

public class Investigation {
    private String id;
    private String title;
    private String description;
    private String category;
    private InvestigationStatus status;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;

    public Investigation() {
        this.status = InvestigationStatus.OPEN;
        this.notes = "";
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Investigation(String id, String title, String description, String category,
                         InvestigationStatus status, String notes, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.status = status == null ? InvestigationStatus.OPEN : status;
        this.notes = notes == null ? "" : notes;
        this.createdAt = createdAt == null ? Instant.now() : createdAt;
        this.updatedAt = updatedAt == null ? this.createdAt : updatedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public InvestigationStatus getStatus() { return status; }
    public void setStatus(InvestigationStatus status) { this.status = status; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public String toString() {
        return title + " (" + id + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Investigation that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
