# CausalTrace Academic Demonstration Workflow

1. **Launch & Auto-Seeded SQLite Overview**
   - Run `mvn compile exec:java`. `DatabaseManager` initializes `causaltrace.db` (7 normalized tables) and seeds Scenarios A, B, and C.
   - Show live KPI counts and custom `Graphics2D` severity/status charts on the **Overview Dashboard**.

2. **Scenario A: Cascading Service Failure (`INV-SCENARIO-A`)**
   - Open **Event Explorer** to inspect chronological events `EVT-A01` through `EVT-A06`.
   - Switch to **Event Timeline** to zoom/pan across component swimlanes and click `EVT-A02` (Auth Token Timeout).
   - Open **Causal Tree** focused on `EVT-A06` (Checkout 503 Outage) to contrast solid confirmed dependencies vs dashed inferred correlations.
   - Open **Root Cause Analysis** to inspect rule `RC01_FAILED_PREREQUISITE` citing `EVT-A02`.

3. **Scenario B: Cyclic Resource Deadlock (`INV-SCENARIO-B`)**
   - Select Scenario B in **Investigations** and open **Dependency Graph**.
   - Click **Detect Cycles**: `CycleDetector` highlights the 3-node deadlock `EVT-B01 -> EVT-B02 -> EVT-B03 -> EVT-B01`, and `TopologicalSorter` explains why a complete linear ordering cannot be constructed.
   - Open **Counterfactual Lab**, break `DEP-B03`, and click **Run & Save Simulation**. Observe `Cycles: 1 -> 0`, `DAG: NO -> YES`, and the resolved deadlock hypothesis in **ComparisonPanel**.

4. **Scenario C: Event Anomaly (`INV-SCENARIO-C`)**
   - Inspect **Root Cause Analysis** for `RC02_TEMPORAL_GAP` (42s telemetry silence), `RC03_REPEATED_EVENT_BURST` (4x retries), and `RC05_MISSING_EXPECTED_EVENT` (missing prior heartbeat).

5. **Experiment History & Report Export**
   - Open **Experiment History** to compare saved counterfactual runs.
   - Open **Reports** to preview the 10-section investigation report and export CSV, JSON, and printable HTML.
