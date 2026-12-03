package com.causaltrace.service;

import com.causaltrace.config.AppLogger;
import com.causaltrace.config.DatabaseManager;
import com.causaltrace.dao.DependencyDAO;
import com.causaltrace.dao.EventDAO;
import com.causaltrace.dao.FindingDAO;
import com.causaltrace.dao.InvestigationDAO;
import com.causaltrace.dao.SimulationDAO;
import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.engine.EventProcessingEngine;
import com.causaltrace.engine.RootCauseAnalysisEngine;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.InvestigationStatus;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.simulation.ComparisonReport;
import com.causaltrace.simulation.CounterfactualScenario;
import com.causaltrace.simulation.CounterfactualSimulationEngine;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Logger;

/**
 * Facade coordinating SQLite persistence, sample seeding, background ExecutorService tasks,
 * root cause analysis, and counterfactual simulation runs.
 */
public class InvestigationService {

    public record DashboardStats(
            int totalInvestigations,
            int totalEventsAnalyzed,
            int totalDependenciesDiscovered,
            int totalAnomaliesDetected,
            Map<InvestigationStatus, Integer> statusDistribution,
            List<Investigation> recentInvestigations,
            List<SimulationRun> recentSimulationRuns,
            List<Event> allEvents
    ) {}

    private static final Logger LOGGER = AppLogger.getLogger(InvestigationService.class);

    private final DatabaseManager dbManager;
    private final InvestigationDAO investigationDAO;
    private final EventDAO eventDAO;
    private final DependencyDAO dependencyDAO;
    private final FindingDAO findingDAO;
    private final SimulationDAO simulationDAO;

    private final EventProcessingEngine eventEngine = new EventProcessingEngine();
    private final DependencyAnalysisEngine dependencyEngine = new DependencyAnalysisEngine();
    private final RootCauseAnalysisEngine rcaEngine = new RootCauseAnalysisEngine();
    private final CounterfactualSimulationEngine simulationEngine = new CounterfactualSimulationEngine();

    private final ExecutorService executorService = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "CausalTrace-Worker");
        t.setDaemon(true);
        return t;
    });

    public InvestigationService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
        this.investigationDAO = new InvestigationDAO(dbManager);
        this.eventDAO = new EventDAO(dbManager);
        this.dependencyDAO = new DependencyDAO(dbManager);
        this.findingDAO = new FindingDAO(dbManager);
        this.simulationDAO = new SimulationDAO(dbManager);
    }

    private static final String DEFAULT_V2_SEED_KEY = "default_scenarios_v2_seeded";

    public synchronized void seedDefaultScenariosIfEmpty() {
        String alreadySeeded = dbManager.getMetadata(DEFAULT_V2_SEED_KEY);
        if ("true".equals(alreadySeeded)) {
            return;
        }
        reseedBuiltInScenarios();
        dbManager.setMetadata(DEFAULT_V2_SEED_KEY, "true");
    }

    public synchronized void reseedBuiltInScenarios() {
        for (SampleScenarioFactory.ScenarioBundle bundle : SampleScenarioFactory.createAllBuiltInScenarios()) {
            if (investigationDAO.findById(bundle.investigation().getId()).isEmpty()) {
                investigationDAO.save(bundle.investigation());
                eventDAO.saveAll(bundle.events());
                dependencyDAO.saveAll(bundle.dependencies());
                List<Finding> findings = rcaEngine.analyze(bundle.investigation().getId(), bundle.events(), bundle.dependencies(), null);
                findingDAO.replaceInvestigationFindings(bundle.investigation().getId(), findings);
            }
        }
        LOGGER.info("Seeded default E-commerce, Education, and Banking scenarios safely into SQLite.");
    }

    public <T> Future<T> submitBackgroundTask(Callable<T> task) {
        return executorService.submit(task);
    }

    public DashboardStats loadDashboardStats() {
        List<Investigation> allInvs = investigationDAO.findAll();
        List<Event> allEvents = eventDAO.findAll();
        List<SimulationRun> allRuns = simulationDAO.findAll();
        return new DashboardStats(
                allInvs.size(),
                allEvents.size(),
                dependencyDAO.countAll(),
                findingDAO.countAllInvestigationFindings(),
                investigationDAO.getStatusDistribution(),
                allInvs,
                allRuns,
                allEvents
        );
    }

    public Investigation createInvestigation(String title, String description, String category, String notes) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Investigation title is required.");
        }
        Instant now = Instant.now();
        Investigation inv = new Investigation(
                "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                title.trim(),
                description == null ? "" : description.trim(),
                (category == null || category.isBlank()) ? "General" : category.trim(),
                InvestigationStatus.OPEN,
                notes == null ? "" : notes.trim(),
                now,
                now
        );
        investigationDAO.save(inv);
        return inv;
    }

    public void saveInvestigation(Investigation inv) {
        inv.setUpdatedAt(Instant.now());
        investigationDAO.save(inv);
    }

    public void deleteInvestigation(String id) {
        investigationDAO.deleteById(id);
    }

    public List<Investigation> listInvestigations() {
        return investigationDAO.findAll();
    }

    public Optional<Investigation> findInvestigation(String id) {
        return investigationDAO.findById(id);
    }

    public List<Event> listEvents(String investigationId) {
        return eventDAO.findByInvestigation(investigationId);
    }

    public void saveEvent(Event event) {
        eventEngine.validateEvent(event);
        eventDAO.save(event);
        recomputeFindings(event.getInvestigationId(), null);
    }

    public void saveEventsBatch(String investigationId, List<Event> events) {
        for (Event e : events) {
            eventEngine.validateEvent(e);
        }
        eventDAO.saveAll(events);
        recomputeFindings(investigationId, null);
    }

    public void deleteEvent(String investigationId, String eventId) {
        eventDAO.deleteById(eventId);
        recomputeFindings(investigationId, null);
    }

    public List<Dependency> listDependencies(String investigationId) {
        return dependencyDAO.findByInvestigation(investigationId);
    }

    public void saveDependency(Dependency dependency) {
        if (dependency.getSourceEventId().equals(dependency.getTargetEventId())) {
            throw new IllegalArgumentException("Cannot link an event directly to itself.");
        }
        dependencyDAO.save(dependency);
        recomputeFindings(dependency.getInvestigationId(), null);
    }

    public void deleteDependency(String investigationId, String dependencyId) {
        dependencyDAO.deleteById(dependencyId);
        recomputeFindings(investigationId, null);
    }

    public List<Finding> listFindings(String investigationId) {
        return findingDAO.findByInvestigation(investigationId);
    }

    public List<Finding> recomputeFindings(String investigationId, String focusTargetEventId) {
        List<Event> events = eventDAO.findByInvestigation(investigationId);
        List<Dependency> deps = dependencyDAO.findByInvestigation(investigationId);
        List<Finding> findings = rcaEngine.analyze(investigationId, events, deps, focusTargetEventId);
        findingDAO.replaceInvestigationFindings(investigationId, findings);
        return findings;
    }

    public DependencyAnalysisEngine.GraphSummary analyzeDependencies(String investigationId) {
        return dependencyEngine.analyze(eventDAO.findByInvestigation(investigationId), dependencyDAO.findByInvestigation(investigationId));
    }

    public CounterfactualSimulationEngine getSimulationEngine() {
        return simulationEngine;
    }

    public EventProcessingEngine getEventEngine() {
        return eventEngine;
    }

    public DependencyAnalysisEngine getDependencyEngine() {
        return dependencyEngine;
    }

    public SimulationRun runAndPersistCounterfactual(String investigationId,
                                                     String simulationName,
                                                     String hypothesisNote,
                                                     CounterfactualScenario modifiedScenario,
                                                     String focusTargetEventId) {
        List<Event> origEvents = eventDAO.findByInvestigation(investigationId);
        List<Dependency> origDeps = dependencyDAO.findByInvestigation(investigationId);
        ComparisonReport report = simulationEngine.runComparison(
                investigationId, origEvents, origDeps, modifiedScenario, focusTargetEventId);
        SimulationRun run = simulationEngine.createSimulationRunRecord(
                investigationId, simulationName, hypothesisNote, report);
        simulationDAO.saveRun(run);
        return run;
    }

    public List<SimulationRun> listSimulationRuns(String investigationId) {
        return simulationDAO.findByInvestigation(investigationId);
    }

    public List<SimulationRun> listAllSimulationRuns() {
        return simulationDAO.findAll();
    }

    public void deleteSimulationRun(String runId) {
        simulationDAO.deleteById(runId);
    }

    public DatabaseManager getDatabaseManager() {
        return dbManager;
    }

    public void shutdown() {
        executorService.shutdownNow();
    }
}
