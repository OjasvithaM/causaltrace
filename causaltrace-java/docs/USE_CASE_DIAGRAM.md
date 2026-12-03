# Use-Case Diagram — CausalTrace

```mermaid
flowchart LR
    Analyst([System Investigator / Analyst])

    subgraph CausalTrace Laboratory
        UC1(Manage Investigations: Create, Open, Rename, Delete)
        UC2(Ingest Events: Manual Entry, Sample Generator, CSV/JSON Import)
        UC3(Inspect Chronological Event Timeline)
        UC4(Explore & Edit Causal Tree Relationships)
        UC5(Run Dependency Graph Algorithms: DFS, BFS, Cycles, Topo Sort)
        UC6(Evaluate Rule-Based Root Cause Hypotheses)
        UC7(Run Counterfactual Perturbations & Compare Outcomes)
        UC8(Review & Compare Experiment History)
        UC9(Export Investigation Reports: CSV, JSON, HTML)
    end

    Analyst --> UC1
    Analyst --> UC2
    Analyst --> UC3
    Analyst --> UC4
    Analyst --> UC5
    Analyst --> UC6
    Analyst --> UC7
    Analyst --> UC8
    Analyst --> UC9
```
