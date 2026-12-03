package com.causaltrace;

import com.causaltrace.engine.EventProcessingEngine;
import com.causaltrace.exception.ValidationException;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Severity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EventProcessingEngineTest {

    private final EventProcessingEngine engine = new EventProcessingEngine();

    @Test
    void validatesAndDetectsDuplicateIds() {
        Instant now = Instant.parse("2026-11-20T10:00:00Z");
        Event e1 = new Event("E1", "INV-1", "Start", EventType.SERVICE_START, "desc", now, "gateway", Severity.INFO, "p1", List.of(), Map.of(), "NOMINAL");
        Event e2 = new Event("E1", "INV-1", "Dup", EventType.ERROR, "desc", now.plusSeconds(5), "gateway", Severity.HIGH, "p1", List.of(), Map.of(), "FAILED");

        assertDoesNotThrow(() -> engine.validateEvent(e1));
        assertEquals(List.of("E1"), engine.detectDuplicateIds(List.of(e1, e2)));
    }

    @Test
    void rejectsInvalidTimestampAndMissingName() {
        assertThrows(ValidationException.class, () -> engine.parseTimestamp("not-a-timestamp"));
        Event invalid = new Event("E2", "INV-1", "", EventType.ERROR, "", Instant.now(), "api", Severity.HIGH, "", List.of(), Map.of(), "FAILED");
        assertThrows(ValidationException.class, () -> engine.validateEvent(invalid));
    }

    @Test
    void exportsAndImportsCsvWithValidation(@TempDir Path tempDir) throws Exception {
        Instant base = Instant.parse("2026-11-20T10:00:00Z");
        Event e1 = new Event("E10", "INV-1", "Gateway Start", EventType.SERVICE_START, "Boot", base, "gateway", Severity.INFO, "p1", List.of(), Map.of(), "NOMINAL");
        Event e2 = new Event("E11", "INV-1", "Timeout", EventType.TIMEOUT, "Slow upstream", base.plusSeconds(30), "auth", Severity.CRITICAL, "p2", List.of("E10"), Map.of(), "FAILED");

        Path csv = tempDir.resolve("events.csv");
        engine.exportToCsv(csv, List.of(e2, e1));

        List<Event> imported = engine.importFromCsv(csv, "INV-1", Set.of());
        assertEquals(2, imported.size());
        assertEquals("E10", imported.get(0).getId());
        assertEquals("E11", imported.get(1).getId());

        Path badCsv = tempDir.resolve("bad.csv");
        Files.writeString(badCsv, "id,name,event_type,timestamp,source_component,severity\nE99,Broken,ERROR,BAD_TS,auth,HIGH\n");
        assertThrows(ValidationException.class, () -> engine.importFromCsv(badCsv, "INV-1", Set.of()));
    }
}
