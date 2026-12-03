package com.causaltrace.service;

import com.causaltrace.model.Dependency;
import com.causaltrace.model.DependencyType;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.InvestigationStatus;
import com.causaltrace.model.Severity;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Provides three practical, easy-to-understand default investigation scenarios across
 * E-commerce, Education, and Banking domains.
 * Legacy scenario builders are retained for backward compatibility and unit-test fixtures.
 */
public final class SampleScenarioFactory {

    public record ScenarioBundle(Investigation investigation, List<Event> events, List<Dependency> dependencies) {}

    private SampleScenarioFactory() {
    }

    public static List<ScenarioBundle> createAllBuiltInScenarios() {
        return List.of(
                createScenario1EcommerceOrderFailure(),
                createScenario2EducationAttendanceNotUpdated(),
                createScenario3BankingAtmWithdrawalFailure()
        );
    }

    public static ScenarioBundle createScenario1EcommerceOrderFailure() {
        String invId = "INV-ECOM-001";
        Instant base = Instant.parse("2026-12-01T10:15:00Z");
        Investigation inv = new Investigation(
                invId,
                "Online Shopping Order Failure",
                "A customer places an order on an online shopping website. The order process starts successfully, but the inventory service fails to respond. As a result, the order cannot be completed.",
                "E-commerce",
                InvestigationStatus.ANALYZED,
                "Possible root cause: Inventory service timeout (EVT-ECOM-04). Test removing or recovering Inventory Service in Counterfactual Lab.",
                base,
                base.plusSeconds(45)
        );

        List<Event> events = List.of(
                new Event("EVT-ECOM-01", invId, "Customer clicks Place Order", EventType.SERVICE_START,
                        "Customer submits checkout cart on the Shopping Website.", base,
                        "Shopping Website", Severity.INFO, "web-checkout-1", List.of(), Map.of("domain", "E-commerce"), "NOMINAL"),
                new Event("EVT-ECOM-02", invId, "Payment verification starts", EventType.DEPENDENCY_CHECK,
                        "Payment Service initiates authorization hold check for the customer card.", base.plusSeconds(3),
                        "Payment Service", Severity.INFO, "pay-worker-2", List.of("EVT-ECOM-01"), Map.of("stage", "payment_init"), "NOMINAL"),
                new Event("EVT-ECOM-03", invId, "Stock availability is requested", EventType.DEPENDENCY_CHECK,
                        "Order flow requests real-time SKU reservation from Inventory Service.", base.plusSeconds(6),
                        "Inventory Service", Severity.LOW, "inv-api-3", List.of("EVT-ECOM-02"), Map.of("sku_count", "2"), "NOMINAL"),
                new Event("EVT-ECOM-04", invId, "Inventory service response times out", EventType.TIMEOUT,
                        "Inventory Service failed to respond within the 5000ms SLA during stock reservation.", base.plusSeconds(14),
                        "Inventory Service", Severity.CRITICAL, "inv-api-3", List.of("EVT-ECOM-03"), Map.of("timeout_ms", "5000"), "FAILED"),
                new Event("EVT-ECOM-05", invId, "Order creation fails", EventType.ERROR,
                        "Order Service aborts order creation because stock confirmation was not received.", base.plusSeconds(16),
                        "Order Service", Severity.CRITICAL, "order-core-4", List.of("EVT-ECOM-04"), Map.of("outcome", "ORDER_FAILED"), "FAILED")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-ECOM-01", invId, "EVT-ECOM-01", "EVT-ECOM-02", DependencyType.PRECEDES, true, 1.0, "Precedes", "Checkout initiates payment verification"),
                new Dependency("DEP-ECOM-02", invId, "EVT-ECOM-02", "EVT-ECOM-03", DependencyType.TRIGGERS, true, 0.95, "Triggers", "Payment check triggers inventory lookup"),
                new Dependency("DEP-ECOM-03", invId, "EVT-ECOM-03", "EVT-ECOM-04", DependencyType.REQUIRES, true, 0.96, "Requires", "Stock request awaits Inventory Service response"),
                new Dependency("DEP-ECOM-04", invId, "EVT-ECOM-04", "EVT-ECOM-05", DependencyType.BLOCKS, true, 0.98, "Blocks", "Inventory timeout blocks order creation"),
                new Dependency("DEP-ECOM-05", invId, "EVT-ECOM-02", "EVT-ECOM-05", DependencyType.INFERRED_CORRELATION, false, 0.65, "Inferred Correlation", "Temporal overlap during checkout session")
        );

        return new ScenarioBundle(inv, events, deps);
    }

    public static ScenarioBundle createScenario2EducationAttendanceNotUpdated() {
        String invId = "INV-EDU-002";
        Instant base = Instant.parse("2026-12-01T09:00:00Z");
        Investigation inv = new Investigation(
                invId,
                "College Attendance Not Updated",
                "A student scans the attendance QR code. The student is successfully verified, but the attendance record is not updated because the database connection fails.",
                "Education",
                InvestigationStatus.ANALYZED,
                "Possible root cause: Attendance database connection failure (EVT-EDU-04).",
                base,
                base.plusSeconds(35)
        );

        List<Event> events = List.of(
                new Event("EVT-EDU-01", invId, "Student scans QR code", EventType.SERVICE_START,
                        "Student scans classroom session QR code using the mobile Attendance App.", base,
                        "Attendance App", Severity.INFO, "mobile-qr-1", List.of(), Map.of("domain", "Education"), "NOMINAL"),
                new Event("EVT-EDU-02", invId, "Student details are verified", EventType.DEPENDENCY_CHECK,
                        "Authentication Service confirms student enrollment and valid session token.", base.plusSeconds(2),
                        "Authentication Service", Severity.INFO, "auth-edu-2", List.of("EVT-EDU-01"), Map.of("verified", "true"), "NOMINAL"),
                new Event("EVT-EDU-03", invId, "Attendance record is submitted", EventType.STATE_CHANGE,
                        "Attendance Service receives verified mark-present payload for persistence.", base.plusSeconds(4),
                        "Attendance Service", Severity.LOW, "att-svc-3", List.of("EVT-EDU-02"), Map.of("status", "MARK_PRESENT"), "NOMINAL"),
                new Event("EVT-EDU-04", invId, "Database connection fails", EventType.ERROR,
                        "Attendance Database connection pool rejected write due to unreachable primary host.", base.plusSeconds(8),
                        "Attendance Database", Severity.CRITICAL, "att-db-4", List.of("EVT-EDU-03"), Map.of("sql_state", "08001"), "FAILED"),
                new Event("EVT-EDU-05", invId, "Attendance is not updated", EventType.ERROR,
                        "College Portal displays stale attendance count because persistence failed.", base.plusSeconds(10),
                        "College Portal", Severity.HIGH, "portal-ui-5", List.of("EVT-EDU-04"), Map.of("outcome", "NOT_UPDATED"), "FAILED")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-EDU-01", invId, "EVT-EDU-01", "EVT-EDU-02", DependencyType.PRECEDES, true, 1.0, "Precedes", "QR scan precedes student verification"),
                new Dependency("DEP-EDU-02", invId, "EVT-EDU-02", "EVT-EDU-03", DependencyType.TRIGGERS, true, 0.95, "Triggers", "Verification triggers attendance submission"),
                new Dependency("DEP-EDU-03", invId, "EVT-EDU-03", "EVT-EDU-04", DependencyType.REQUIRES, true, 0.97, "Requires", "Submission requires live Attendance Database connection"),
                new Dependency("DEP-EDU-04", invId, "EVT-EDU-04", "EVT-EDU-05", DependencyType.BLOCKS, true, 0.98, "Blocks", "Database failure prevents portal update"),
                new Dependency("DEP-EDU-05", invId, "EVT-EDU-01", "EVT-EDU-05", DependencyType.INFERRED_CORRELATION, false, 0.60, "Inferred Correlation", "Same student session ID across scan and portal view")
        );

        return new ScenarioBundle(inv, events, deps);
    }

    public static ScenarioBundle createScenario3BankingAtmWithdrawalFailure() {
        String invId = "INV-BANK-003";
        Instant base = Instant.parse("2026-12-01T11:30:00Z");
        Investigation inv = new Investigation(
                invId,
                "ATM Cash Withdrawal Failure",
                "A customer attempts to withdraw cash from an ATM. The card is accepted and the PIN is verified, but the bank server does not respond to the withdrawal request. The ATM transaction fails. Ledger deduction status remains unresolved without bank confirmation evidence.",
                "Banking",
                InvestigationStatus.IN_PROGRESS,
                "Possible root cause: Bank server communication timeout (EVT-BANK-04). Do NOT assume funds were or were not deducted without bank reconciliation evidence.",
                base,
                base.plusSeconds(50)
        );

        List<Event> events = List.of(
                new Event("EVT-BANK-01", invId, "Customer inserts ATM card", EventType.SERVICE_START,
                        "ATM System reads EMV chip and initializes withdrawal session.", base,
                        "ATM System", Severity.INFO, "atm-term-1", List.of(), Map.of("domain", "Banking"), "NOMINAL"),
                new Event("EVT-BANK-02", invId, "PIN is verified", EventType.DEPENDENCY_CHECK,
                        "Authentication Service validates encrypted PIN block successfully.", base.plusSeconds(4),
                        "Authentication Service", Severity.INFO, "pin-auth-2", List.of("EVT-BANK-01"), Map.of("pin_valid", "true"), "NOMINAL"),
                new Event("EVT-BANK-03", invId, "Withdrawal request is submitted", EventType.STATE_CHANGE,
                        "ATM System dispatches ISO-8583 cash withdrawal authorization request.", base.plusSeconds(7),
                        "ATM System", Severity.LOW, "atm-term-1", List.of("EVT-BANK-02"), Map.of("ledger_confirmation", "PENDING"), "NOMINAL"),
                new Event("EVT-BANK-04", invId, "Bank server communication times out", EventType.TIMEOUT,
                        "Bank Server did not acknowledge the withdrawal authorization request within timeout window.", base.plusSeconds(22),
                        "Bank Server", Severity.CRITICAL, "bank-core-4", List.of("EVT-BANK-03"), Map.of("confirmation_evidence", "MISSING"), "FAILED"),
                new Event("EVT-BANK-05", invId, "Withdrawal transaction fails", EventType.ERROR,
                        "ATM System cancels cash dispense. Account deduction status is UNRESOLVED pending bank reconciliation evidence.", base.plusSeconds(24),
                        "ATM System", Severity.CRITICAL, "atm-term-1", List.of("EVT-BANK-04"), Map.of("settlement_state", "UNRESOLVED"), "PENDING")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-BANK-01", invId, "EVT-BANK-01", "EVT-BANK-02", DependencyType.PRECEDES, true, 1.0, "Precedes", "Card read precedes PIN verification"),
                new Dependency("DEP-BANK-02", invId, "EVT-BANK-02", "EVT-BANK-03", DependencyType.TRIGGERS, true, 0.95, "Triggers", "PIN verification enables withdrawal request"),
                new Dependency("DEP-BANK-03", invId, "EVT-BANK-03", "EVT-BANK-04", DependencyType.REQUIRES, true, 0.96, "Requires", "Withdrawal requires Bank Server acknowledgment"),
                new Dependency("DEP-BANK-04", invId, "EVT-BANK-04", "EVT-BANK-05", DependencyType.BLOCKS, true, 0.98, "Blocks", "Server timeout blocks cash dispensing and leaves settlement unresolved"),
                new Dependency("DEP-BANK-05", invId, "EVT-BANK-03", "EVT-BANK-05", DependencyType.INFERRED_CORRELATION, false, 0.70, "Inferred Correlation", "Timeout does not confirm whether debit posted on host")
        );

        return new ScenarioBundle(inv, events, deps);
    }

    /**
     * Legacy Scenario A retained for backward compatibility and unit-test fixtures.
     */
    @Deprecated
    public static ScenarioBundle createScenarioAServiceFailure() {
        String invId = "INV-SCENARIO-A";
        Instant base = Instant.parse("2026-11-18T14:00:00Z");
        Investigation inv = new Investigation(
                invId,
                "Legacy Scenario A: Checkout API Cascading Service Failure",
                "Legacy simulated distributed checkout outage.",
                "Service Failure",
                InvestigationStatus.ANALYZED,
                "Legacy fixture.",
                base,
                base.plusSeconds(120)
        );

        List<Event> events = List.of(
                new Event("EVT-A01", invId, "Gateway Boot & Route Sync", EventType.SERVICE_START,
                        "API Gateway initialized routing table and health probes.", base,
                        "api-gateway", Severity.INFO, "pid-101", List.of(), Map.of("region", "us-east"), "NOMINAL"),
                new Event("EVT-A02", invId, "Auth Token Verification Timeout", EventType.TIMEOUT,
                        "Auth-Service failed to respond within 2000ms SLA during token introspection.", base.plusSeconds(8),
                        "auth-service", Severity.CRITICAL, "pid-204", List.of("EVT-A01"), Map.of("latency_ms", "2040"), "FAILED"),
                new Event("EVT-A03", invId, "Order Worker Fallback Queue Spike", EventType.STATE_CHANGE,
                        "Order worker queued unverified requests awaiting auth retry.", base.plusSeconds(14),
                        "order-worker", Severity.HIGH, "pid-305", List.of("EVT-A02"), Map.of("queue_depth", "480"), "DEGRADED"),
                new Event("EVT-A04", invId, "DB Connection Pool Exhaustion", EventType.RESOURCE_LOCK,
                        "All 64 checkout database connections held by stalled order transactions.", base.plusSeconds(22),
                        "postgres-pool", Severity.HIGH, "pid-410", List.of("EVT-A03"), Map.of("active_conns", "64/64"), "DEGRADED"),
                new Event("EVT-A05", invId, "Payment Adapter Circuit Open", EventType.DEPENDENCY_CHECK,
                        "Circuit breaker tripped after 5 consecutive DB lock timeouts.", base.plusSeconds(29),
                        "payment-adapter", Severity.HIGH, "pid-512", List.of("EVT-A04"), Map.of("state", "OPEN"), "DEGRADED"),
                new Event("EVT-A06", invId, "Checkout Service 503 Outage", EventType.ERROR,
                        "Checkout endpoint returned HTTP 503 Service Unavailable to all clients.", base.plusSeconds(35),
                        "checkout-api", Severity.CRITICAL, "pid-601", List.of("EVT-A05"), Map.of("http_status", "503"), "FAILED")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-A01", invId, "EVT-A01", "EVT-A02", DependencyType.PRECEDES, true, 1.0, "Precedes", "Gateway routes to Auth"),
                new Dependency("DEP-A02", invId, "EVT-A02", "EVT-A03", DependencyType.TRIGGERS, true, 0.95, "Triggers", "Auth timeout stalls worker"),
                new Dependency("DEP-A03", invId, "EVT-A03", "EVT-A04", DependencyType.TRIGGERS, true, 0.92, "Triggers", "Queued workers hold DB sockets"),
                new Dependency("DEP-A04", invId, "EVT-A04", "EVT-A05", DependencyType.BLOCKS, true, 0.9, "Blocks", "Exhausted pool trips circuit"),
                new Dependency("DEP-A05", invId, "EVT-A05", "EVT-A06", DependencyType.REQUIRES, true, 0.98, "Requires", "Checkout requires healthy payment"),
                new Dependency("DEP-A06", invId, "EVT-A02", "EVT-A06", DependencyType.INFERRED_CORRELATION, false, 0.72, "Inferred Correlation", "Temporal proximity to failure")
        );

        return new ScenarioBundle(inv, events, deps);
    }

    /**
     * Legacy Scenario B retained for cyclic graph algorithm unit tests.
     */
    @Deprecated
    public static ScenarioBundle createScenarioBResourceCycle() {
        String invId = "INV-SCENARIO-B";
        Instant base = Instant.parse("2026-11-19T09:30:00Z");
        Investigation inv = new Investigation(
                invId,
                "Legacy Scenario B: Distributed Resource Lock Cycle Deadlock",
                "Legacy cyclic deadlock fixture.",
                "Resource Dependency Problem",
                InvestigationStatus.IN_PROGRESS,
                "Legacy fixture.",
                base,
                base.plusSeconds(90)
        );

        List<Event> events = List.of(
                new Event("EVT-B01", invId, "Inventory Cache Lock Acquired", EventType.RESOURCE_LOCK,
                        "Cache coordinator acquired exclusive shard lock L-88.", base,
                        "cache-service", Severity.MEDIUM, "pid-701", List.of(), Map.of("lock", "L-88"), "DEGRADED"),
                new Event("EVT-B02", invId, "Billing Ledger Wait State", EventType.RESOURCE_LOCK,
                        "Billing service acquired ledger lock L-92 and requested cache shard L-88.", base.plusSeconds(5),
                        "billing-service", Severity.HIGH, "pid-702", List.of("EVT-B01"), Map.of("lock", "L-92"), "DEGRADED"),
                new Event("EVT-B03", invId, "Auth Session Mutex Wait", EventType.RESOURCE_LOCK,
                        "Auth session manager acquired mutex M-14 and waited on Billing ledger lock L-92.", base.plusSeconds(11),
                        "auth-service", Severity.HIGH, "pid-703", List.of("EVT-B02"), Map.of("mutex", "M-14"), "DEGRADED"),
                new Event("EVT-B04", invId, "Deadlock Watchdog Timeout", EventType.TIMEOUT,
                        "Deadlock monitor flagged mutual circular wait across Cache -> Billing -> Auth -> Cache.", base.plusSeconds(18),
                        "watchdog-daemon", Severity.CRITICAL, "pid-799", List.of("EVT-B01", "EVT-B02", "EVT-B03"), Map.of("cycle_len", "3"), "FAILED"),
                new Event("EVT-B05", invId, "Cluster Transaction Abort", EventType.ERROR,
                        "Distributed transaction coordinator aborted pending batch commits.", base.plusSeconds(24),
                        "tx-coordinator", Severity.CRITICAL, "pid-800", List.of("EVT-B04"), Map.of("aborted_tx", "19"), "FAILED")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-B01", invId, "EVT-B01", "EVT-B02", DependencyType.BLOCKS, true, 1.0, "Blocks", "Cache blocks Billing"),
                new Dependency("DEP-B02", invId, "EVT-B02", "EVT-B03", DependencyType.BLOCKS, true, 1.0, "Blocks", "Billing blocks Auth"),
                new Dependency("DEP-B03", invId, "EVT-B03", "EVT-B01", DependencyType.BLOCKS, true, 1.0, "Blocks (Cycle)", "Auth holds mutex needed by Cache"),
                new Dependency("DEP-B04", invId, "EVT-B03", "EVT-B04", DependencyType.TRIGGERS, true, 0.9, "Triggers", "Contention triggers watchdog"),
                new Dependency("DEP-B05", invId, "EVT-B04", "EVT-B05", DependencyType.TRIGGERS, true, 0.95, "Triggers", "Watchdog triggers abort")
        );

        return new ScenarioBundle(inv, events, deps);
    }

    /**
     * Legacy Scenario C retained for anomaly detection unit tests.
     */
    @Deprecated
    public static ScenarioBundle createScenarioCEventAnomaly() {
        String invId = "INV-SCENARIO-C";
        Instant base = Instant.parse("2026-11-20T16:45:00Z");
        Investigation inv = new Investigation(
                invId,
                "Legacy Scenario C: Telemetry Silence, Retry Burst & Missing Heartbeat",
                "Legacy event anomaly fixture.",
                "Event Anomaly",
                InvestigationStatus.OPEN,
                "Legacy fixture.",
                base,
                base.plusSeconds(150)
        );

        List<Event> events = List.of(
                new Event("EVT-C01", invId, "Telemetry Stream Connected", EventType.SERVICE_START,
                        "Edge collector established TLS stream to ingestion cluster.", base,
                        "edge-collector", Severity.INFO, "pid-901", List.of(), Map.of("protocol", "gRPC"), "NOMINAL"),
                new Event("EVT-C02", invId, "Collector Heartbeat OK", EventType.HEARTBEAT,
                        "Regular 5s heartbeat acknowledged.", base.plusSeconds(5),
                        "edge-collector", Severity.INFO, "pid-901", List.of("EVT-C01"), Map.of(), "NOMINAL"),
                new Event("EVT-C03", invId, "Post-Blackout Ingestion Retry #1", EventType.TIMEOUT,
                        "Ingestion worker retried after 42-second telemetry silence.", base.plusSeconds(47),
                        "ingestion-worker", Severity.MEDIUM, "pid-905", List.of("EVT-C02"), Map.of("retry", "1"), "DEGRADED"),
                new Event("EVT-C04", invId, "Ingestion Retry Burst #2", EventType.TIMEOUT,
                        "Worker retry attempt #2 timed out waiting on partition leader.", base.plusSeconds(50),
                        "ingestion-worker", Severity.HIGH, "pid-905", List.of("EVT-C03"), Map.of("retry", "2"), "DEGRADED"),
                new Event("EVT-C05", invId, "Ingestion Retry Burst #3", EventType.TIMEOUT,
                        "Worker retry attempt #3 timed out.", base.plusSeconds(53),
                        "ingestion-worker", Severity.HIGH, "pid-905", List.of("EVT-C04"), Map.of("retry", "3"), "DEGRADED"),
                new Event("EVT-C06", invId, "Ingestion Retry Burst #4", EventType.TIMEOUT,
                        "Worker retry attempt #4 hit backoff limit.", base.plusSeconds(56),
                        "ingestion-worker", Severity.HIGH, "pid-905", List.of("EVT-C05"), Map.of("retry", "4"), "DEGRADED"),
                new Event("EVT-C07", invId, "Storage Broker Unhandled Crash", EventType.ERROR,
                        "Storage broker terminated unexpectedly without prior heartbeat or startup log.", base.plusSeconds(62),
                        "storage-broker", Severity.CRITICAL, "pid-920", List.of("EVT-C06"), Map.of("exit_code", "137"), "FAILED")
        );

        List<Dependency> deps = List.of(
                new Dependency("DEP-C01", invId, "EVT-C01", "EVT-C02", DependencyType.PRECEDES, true, 1.0, "Precedes", "Startup before heartbeat"),
                new Dependency("DEP-C02", invId, "EVT-C02", "EVT-C03", DependencyType.INFERRED_CORRELATION, false, 0.55, "Inferred Gap", "Observed after 42s gap"),
                new Dependency("DEP-C03", invId, "EVT-C03", "EVT-C04", DependencyType.TRIGGERS, true, 0.85, "Triggers", "Retry cascade"),
                new Dependency("DEP-C04", invId, "EVT-C04", "EVT-C05", DependencyType.TRIGGERS, true, 0.85, "Triggers", "Retry cascade"),
                new Dependency("DEP-C05", invId, "EVT-C05", "EVT-C06", DependencyType.TRIGGERS, true, 0.85, "Triggers", "Retry cascade"),
                new Dependency("DEP-C06", invId, "EVT-C06", "EVT-C07", DependencyType.INFERRED_CORRELATION, false, 0.70, "Inferred Correlation", "Burst precedes broker crash")
        );

        return new ScenarioBundle(inv, events, deps);
    }
}
