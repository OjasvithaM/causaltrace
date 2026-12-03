# CausalTrace – The Digital Event Investigation & Counterfactual Simulation Laboratory

> **"Don't Just See What Failed. Reconstruct Why It Failed."**

CausalTrace is a Java 17 desktop laboratory built with **Java Swing**, **custom `Graphics2D` visualizations**, **SQLite (JDBC)**, **graph & causal-analysis algorithms**, and **JUnit 5**. It enables engineers and investigators to reconstruct chronological event sequences, inspect dependency graphs and causal trees, run transparent rule-based root cause hypotheses, and perform controlled counterfactual what-if simulations.

## Technology Stack

- **Language:** Java 17+
- **Desktop GUI:** Java Swing + Custom `Graphics2D` Visualizations (`TimelinePanel`, `CausalTreePanel`, `DependencyGraphPanel`, `ComparisonPanel`, `ActivityChartPanel`)
- **Database:** SQLite via `sqlite-jdbc` (7 normalized relational tables with `PRAGMA foreign_keys = ON` and transactional rollbacks)
- **Build & Test:** Apache Maven + JUnit 5
- **Concurrency:** `SwingWorker` + `ExecutorService` (`Callable` / `Future`)
- **Serialization:** CSV + JSON (`Gson`) + Printable HTML Reports

## Prerequisites

- JDK 17 or JDK 21 installed (`java -version`)
- Apache Maven 3.8+ (`mvn -version`)
- Optional: Eclipse IDE for Java Developers (with m2e Maven integration)

## Installation & Execution (Terminal)

```bash
cd causaltrace-java

# 1. Run all JUnit 5 unit and SQLite persistence tests
mvn test

# 2. Launch the Java Swing desktop application
mvn compile exec:java

# 3. Or package a standalone runnable JAR
mvn clean package
java -jar target/causaltrace-lab-1.0.0.jar
```

## Importing into Eclipse IDE

1. Open Eclipse IDE -> **File -> Import... -> Maven -> Existing Maven Projects**.
2. Browse to the `causaltrace-java/` directory containing `pom.xml`.
3. Click **Finish** and allow Maven to resolve `sqlite-jdbc`, `gson`, `slf4j-simple`, and `junit-jupiter`.
4. Right-click `src/main/java/com/causaltrace/Main.java` -> **Run As -> Java Application**.
5. Right-click `src/test/java` -> **Run As -> JUnit Test** to run the 5 test suites.

## Built-in Sample Datasets

On first launch, `Main` initializes `causaltrace.db` and safely seeds three practical default investigations across distinct domains (without overwriting or duplicating existing user records):
- **Scenario 1 (`INV-ECOM-001`, E-commerce):** Online Shopping Order Failure (`samples/scenario_1_ecommerce_order.csv`)
- **Scenario 2 (`INV-EDU-002`, Education):** College Attendance Not Updated (`samples/scenario_2_education_attendance.csv`)
- **Scenario 3 (`INV-BANK-003`, Banking):** ATM Cash Withdrawal Failure with unresolved settlement tracking (`samples/scenario_3_banking_atm.json`)

Users can also create custom investigations across any domain using **+ Create New Investigation**, edit or delete scenarios safely, and export/import CSV or JSON event files. Local execution logs are written automatically to `logs/causaltrace.log`.
