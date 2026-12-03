# CausalTrace Architecture Guide

## Layered Object-Oriented Architecture

```
+-------------------------------------------------------------------+
| Presentation & Custom Visualization Layer (Swing EDT)             |
| MainFrame, DashboardPanel, InvestigationPanel, EventExplorerPanel |
| AnalysisPanel, CounterfactualPanel, HistoryPanel, ReportPanel     |
| Graphics2D: TimelinePanel, CausalTreePanel, DependencyGraphPanel  |
+---------------------------------+---------------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
| Controller & Application Service Layer                            |
| InvestigationController  <--->  InvestigationService (Executor)     |
| SampleScenarioFactory, ReportGenerator                            |
+---------------------------------+---------------------------------+
                                  |
          +-----------------------+-----------------------+
          v                                               v
+-----------------------------------+   +---------------------------+
| Core Engines & Algorithms         |   | Counterfactual Engine     |
| EventProcessingEngine             |   | CounterfactualScenario    |
| DependencyAnalysisEngine          |   | CounterfactualSimulation  |
| RootCauseAnalysisEngine           |   | ComparisonReport          |
| Graph, DFS, BFS, CycleDetector,   |   +-------------+-------------+
| TopologicalSorter (Kahn + PQ)     |                 |
+-----------------------------------+                 |
          |                                           |
          +-----------------------+-------------------+
                                  v
+-------------------------------------------------------------------+
| Persistence Layer (SQLite + JDBC)                                 |
| DatabaseManager (WAL, FK enforcement, executeInTransaction)       |
| InvestigationDAO, EventDAO, DependencyDAO, FindingDAO, SimDAO     |
+-------------------------------------------------------------------+
```

## Concurrency Model

- Long-running database aggregations, root cause rule evaluations, and counterfactual comparisons execute off the Swing Event Dispatch Thread using `SwingWorker` and `InvestigationService.submitBackgroundTask(Callable<T>)` backed by a 4-thread `ExecutorService`.
- UI components are updated strictly inside `SwingWorker.done()` or `SwingUtilities.invokeLater(...)`.
- `MainFrame` provides an indeterminate `JProgressBar` and status indicator during active background jobs.

## Epistemological Safeguards

1. **Observed vs. Inferred Separation:** `Dependency.confirmed` distinguishes explicitly observed system relationships from `INFERRED_CORRELATION` edges (`solid cyan` vs `dashed violet` in `CausalTreePanel`).
2. **Temporal Order != Causation:** `RootCauseAnalysisEngine` evaluates 6 explicit rules (`RC01`..`RC07`) and attaches `RULE_BASED_HYPOTHESIS` labels citing exact event IDs, evidence, and next verification steps.
3. **Controlled Counterfactuals:** `CounterfactualSimulationEngine` clones events and dependencies into an isolated `CounterfactualScenario` before running differential comparisons, guaranteeing the baseline investigation is never overwritten.
