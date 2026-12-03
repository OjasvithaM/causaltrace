# UML Class Diagram — CausalTrace

```mermaid
classDiagram
    class Main {
        +main(String[] args)
    }
    class DatabaseManager {
        -String jdbcUrl
        +getConnection() Connection
        +initializeDatabase()
        +executeInTransaction(SqlTransactionWork) T
    }
    class InvestigationService {
        -ExecutorService executorService
        +loadDashboardStats() DashboardStats
        +createInvestigation(...) Investigation
        +saveEvent(Event)
        +saveDependency(Dependency)
        +recomputeFindings(String, String) List~Finding~
        +runAndPersistCounterfactual(...) SimulationRun
    }
    class Investigation {
        -String id
        -String title
        -String category
        -InvestigationStatus status
        -Instant createdAt
        -Instant updatedAt
    }
    class Event {
        -String id
        -String investigationId
        -String name
        -EventType eventType
        -Instant timestamp
        -String sourceComponent
        -Severity severity
        -String componentState
        +copy() Event
    }
    class Dependency {
        -String id
        -String sourceEventId
        -String targetEventId
        -DependencyType dependencyType
        -boolean confirmed
        +copy() Dependency
    }
    class Finding {
        -String id
        -String ruleCode
        -String title
        -double confidenceScore
        -String hypothesisLabel
    }
    class Graph {
        -Map nodes
        -Map outgoing
        -Map incoming
        +addNode(GraphNode)
        +addEdge(GraphEdge)
    }
    class DFS {
        +traverse(Graph, String) List~String~
        +findAncestors(Graph, String) Set~String~
    }
    class BFS {
        +traverse(Graph, String) List~String~
        +findShortestPath(Graph, String, String) List~String~
    }
    class CycleDetector {
        +detectCycles(Graph) List~List~String~~
        +hasCycle(Graph) boolean
        +wouldCreateCycle(Graph, String, String) boolean
    }
    class TopologicalSorter {
        +sort(Graph) TopologicalSortResult
    }
    class RootCauseAnalysisEngine {
        +analyze(String, List~Event~, List~Dependency~, String) List~Finding~
    }
    class CounterfactualSimulationEngine {
        +createScenario(...) CounterfactualScenario
        +removeEvent(...)
        +changeEventTimestamp(...)
        +removeDependency(...)
        +runComparison(...) ComparisonReport
    }

    Main --> DatabaseManager
    Main --> InvestigationService
    InvestigationService --> DatabaseManager
    InvestigationService --> RootCauseAnalysisEngine
    InvestigationService --> CounterfactualSimulationEngine
    Investigation "1" *-- "*" Event
    Investigation "1" *-- "*" Dependency
    Investigation "1" *-- "*" Finding
    RootCauseAnalysisEngine --> DependencyAnalysisEngine
    DependencyAnalysisEngine --> Graph
    DependencyAnalysisEngine --> DFS
    DependencyAnalysisEngine --> BFS
    DependencyAnalysisEngine --> CycleDetector
    DependencyAnalysisEngine --> TopologicalSorter
```
