package com.causaltrace;

import com.causaltrace.service.SampleScenarioFactory;
import com.causaltrace.simulation.ComparisonReport;
import com.causaltrace.simulation.CounterfactualScenario;
import com.causaltrace.simulation.CounterfactualSimulationEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CounterfactualSimulationEngineTest {

    private final CounterfactualSimulationEngine simEngine = new CounterfactualSimulationEngine();

    @Test
    void breakingCycleEdgeRestoresAcyclicGraphAndResolvesCycleFinding() {
        var bundle = SampleScenarioFactory.createScenarioBResourceCycle();
        CounterfactualScenario scenario = simEngine.createScenario(
                bundle.investigation().getId(), bundle.events(), bundle.dependencies());

        simEngine.removeDependency(scenario, "DEP-B03");
        ComparisonReport report = simEngine.runComparison(
                bundle.investigation().getId(), bundle.events(), bundle.dependencies(), scenario, "EVT-B05");

        assertFalse(report.getOriginalGraphSummary().cycles().isEmpty());
        assertTrue(report.getModifiedGraphSummary().cycles().isEmpty());
        assertTrue(report.getModifiedGraphSummary().topologicalResult().acyclic());
        assertTrue(report.getResolvedFindings().stream().anyMatch(f -> "RC04_CYCLIC_DEPENDENCY".equals(f.getRuleCode())));
    }

    @Test
    void recoveringInventoryServiceResolvesEcommercePrerequisiteFailureWithoutMutatingOriginal() {
        var bundle = SampleScenarioFactory.createScenario1EcommerceOrderFailure();
        CounterfactualScenario scenario = simEngine.createScenario(
                bundle.investigation().getId(), bundle.events(), bundle.dependencies());

        simEngine.setComponentState(scenario, "Inventory Service", "NOMINAL");
        ComparisonReport report = simEngine.runComparison(
                bundle.investigation().getId(), bundle.events(), bundle.dependencies(), scenario, "EVT-ECOM-05");

        assertEquals(5, report.getOriginalEvents().size());
        assertEquals(5, report.getModifiedEvents().size());
        assertTrue(report.getResolvedFindings().stream().anyMatch(f -> "RC01_FAILED_PREREQUISITE".equals(f.getRuleCode())));
        assertFalse(report.getReplaySteps().isEmpty());
    }
}
