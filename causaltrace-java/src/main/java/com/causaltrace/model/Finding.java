package com.causaltrace.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Finding {
    private String id;
    private String investigationId;
    private String simulationRunId;
    private String title;
    private String targetEventId;
    private List<String> relatedEventIds;
    private String evidenceUsed;
    private String reasonForFlagging;
    private double confidenceScore;
    private String priorityLevel;
    private String nextStep;
    private String ruleCode;
    private String hypothesisLabel;

    public Finding() {
        this.relatedEventIds = new ArrayList<>();
        this.hypothesisLabel = "RULE_BASED_HYPOTHESIS";
        this.priorityLevel = "MEDIUM";
    }

    public Finding(String id, String investigationId, String simulationRunId, String title,
                   String targetEventId, List<String> relatedEventIds, String evidenceUsed,
                   String reasonForFlagging, double confidenceScore, String priorityLevel,
                   String nextStep, String ruleCode, String hypothesisLabel) {
        this.id = id;
        this.investigationId = investigationId;
        this.simulationRunId = simulationRunId;
        this.title = title;
        this.targetEventId = targetEventId == null ? "" : targetEventId;
        this.relatedEventIds = relatedEventIds == null ? new ArrayList<>() : new ArrayList<>(relatedEventIds);
        this.evidenceUsed = evidenceUsed;
        this.reasonForFlagging = reasonForFlagging;
        this.confidenceScore = Math.max(0.0, Math.min(1.0, confidenceScore));
        this.priorityLevel = priorityLevel;
        this.nextStep = nextStep;
        this.ruleCode = ruleCode;
        this.hypothesisLabel = (hypothesisLabel == null || hypothesisLabel.isBlank())
                ? "RULE_BASED_HYPOTHESIS" : hypothesisLabel;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getInvestigationId() { return investigationId; }
    public void setInvestigationId(String investigationId) { this.investigationId = investigationId; }

    public String getSimulationRunId() { return simulationRunId; }
    public void setSimulationRunId(String simulationRunId) { this.simulationRunId = simulationRunId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTargetEventId() { return targetEventId; }
    public void setTargetEventId(String targetEventId) { this.targetEventId = targetEventId; }

    public List<String> getRelatedEventIds() { return relatedEventIds; }
    public void setRelatedEventIds(List<String> relatedEventIds) {
        this.relatedEventIds = relatedEventIds == null ? new ArrayList<>() : new ArrayList<>(relatedEventIds);
    }

    public String getEvidenceUsed() { return evidenceUsed; }
    public void setEvidenceUsed(String evidenceUsed) { this.evidenceUsed = evidenceUsed; }

    public String getReasonForFlagging() { return reasonForFlagging; }
    public void setReasonForFlagging(String reasonForFlagging) { this.reasonForFlagging = reasonForFlagging; }

    public double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(double confidenceScore) { this.confidenceScore = confidenceScore; }

    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }

    public String getNextStep() { return nextStep; }
    public void setNextStep(String nextStep) { this.nextStep = nextStep; }

    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }

    public String getHypothesisLabel() { return hypothesisLabel; }
    public void setHypothesisLabel(String hypothesisLabel) { this.hypothesisLabel = hypothesisLabel; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Finding finding)) return false;
        return Objects.equals(id, finding.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
