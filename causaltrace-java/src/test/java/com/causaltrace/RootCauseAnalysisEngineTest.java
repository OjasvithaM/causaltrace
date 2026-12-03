package com.causaltrace;

import com.causaltrace.engine.RootCauseAnalysisEngine;
import com.causaltrace.model.Finding;
import com.causaltrace.service.SampleScenarioFactory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RootCauseAnalysisEngineTest {

    private final RootCauseAnalysisEngine rcaEngine = new RootCauseAnalysisEngine();

    @Test
    void identifiesInventoryTimeoutInEcommerceScenarioAsRuleBasedHypothesis() {
        var bundle = SampleScenarioFactory.createScenario1EcommerceOrderFailure();
        List<Finding> findings = rcaEngine.analyze(bundle.investigation().getId(), bundle.events(), bundle.dependencies(), "EVT-ECOM-05");

        assertFalse(findings.isEmpty());
        assertTrue(findings.stream().anyMatch(f -> "RC01_FAILED_PREREQUISITE".equals(f.getRuleCode())));
        assertTrue(findings.stream().anyMatch(f -> f.getEvidenceUsed().contains("EVT-ECOM-04")));
        assertTrue(findings.stream().allMatch(f -> f.getHypothesisLabel().contains("RULE_BASED_HYPOTHESIS")));
    }

    @Test
    void flagsAtmWithdrawalTimeoutAsUnresolvedWithoutAssumingLedgerDeduction() {
        var bundle = SampleScenarioFactory.createScenario3BankingAtmWithdrawalFailure();
        List<Finding> findings = rcaEngine.analyze(bundle.investigation().getId(), bundle.events(), bundle.dependencies(), "EVT-BANK-05");

        assertTrue(findings.stream().anyMatch(f -> "RC01_FAILED_PREREQUISITE".equals(f.getRuleCode())));
        assertTrue(findings.stream().anyMatch(f -> "RC06_UNRESOLVED_OUTCOME".equals(f.getRuleCode())));
    }

    @Test
    void detectsTemporalGapBurstAndMissingTelemetryInAnomalyFixture() {
        var bundle = SampleScenarioFactory.createScenarioCEventAnomaly();
        List<Finding> findings = rcaEngine.analyze(bundle.investigation().getId(), bundle.events(), bundle.dependencies(), null);

        assertTrue(findings.stream().anyMatch(f -> "RC02_TEMPORAL_GAP".equals(f.getRuleCode())));
        assertTrue(findings.stream().anyMatch(f -> "RC03_REPEATED_EVENT_BURST".equals(f.getRuleCode())));
        assertTrue(findings.stream().anyMatch(f -> "RC05_MISSING_EXPECTED_EVENT".equals(f.getRuleCode())));
    }
}
