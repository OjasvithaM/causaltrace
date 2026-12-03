package com.causaltrace;

import com.causaltrace.config.DatabaseManager;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.InvestigationStatus;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.service.InvestigationService;
import com.causaltrace.simulation.CounterfactualScenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabasePersistenceTest {

    @Test
    void initializesSchemaSeedsThreeDomainScenariosSafelyAndPersistsCustomAndCounterfactualRuns(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("test_causaltrace.db");
        DatabaseManager db = new DatabaseManager("jdbc:sqlite:" + dbFile.toAbsolutePath());
        db.initializeDatabase();

        InvestigationService service = new InvestigationService(db);
        service.seedDefaultScenariosIfEmpty();

        List<Investigation> investigations = service.listInvestigations();
        assertEquals(3, investigations.size());
        assertTrue(investigations.stream().anyMatch(i -> "INV-ECOM-001".equals(i.getId())));
        assertTrue(investigations.stream().anyMatch(i -> "INV-EDU-002".equals(i.getId())));
        assertTrue(investigations.stream().anyMatch(i -> "INV-BANK-003".equals(i.getId())));

        // Creating a custom investigation must persist and must not be overwritten on repeated seeding
        Instant now = Instant.now();
        Investigation custom = new Investigation(
                "INV-CUSTOM-99",
                "Custom Payment Gateway Slowdown",
                "User-authored investigation scenario.",
                "E-commerce",
                InvestigationStatus.OPEN,
                "",
                now,
                now
        );
        service.saveInvestigation(custom);
        service.seedDefaultScenariosIfEmpty();
        assertEquals(4, service.listInvestigations().size());

        String invId = "INV-ECOM-001";
        CounterfactualScenario scenario = service.getSimulationEngine().createScenario(
                invId, service.listEvents(invId), service.listDependencies(invId));
        service.getSimulationEngine().setComponentState(scenario, "Inventory Service", "NOMINAL");

        SimulationRun savedRun = service.runAndPersistCounterfactual(
                invId, "Inventory Recovery Test", "Test recovering Inventory Service", scenario, "EVT-ECOM-05");
        assertNotNull(savedRun.getId());

        // Re-instantiate service against same SQLite file to verify persistence across restarts
        InvestigationService reloaded = new InvestigationService(new DatabaseManager("jdbc:sqlite:" + dbFile.toAbsolutePath()));
        assertEquals(4, reloaded.listInvestigations().size());
        List<SimulationRun> runs = reloaded.listSimulationRuns(invId);
        assertEquals(1, runs.size());
        assertEquals("Inventory Recovery Test", runs.get(0).getName());
        assertEquals(1, runs.get(0).getChanges().size());
    }
}
