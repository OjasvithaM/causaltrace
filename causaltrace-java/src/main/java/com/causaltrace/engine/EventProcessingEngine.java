package com.causaltrace.engine;

import com.causaltrace.exception.ValidationException;
import com.causaltrace.model.Event;
import com.causaltrace.model.EventType;
import com.causaltrace.model.Severity;
import com.causaltrace.util.JsonUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates events, detects duplicates, sorts chronologically, computes time gaps,
 * and imports/exports CSV & JSON datasets with strict validation error reporting.
 */
public class EventProcessingEngine {

    public record TimeGap(String earlierEventId, String laterEventId, long seconds) {}

    public void validateEvent(Event event) {
        if (event == null) {
            throw new ValidationException("Event cannot be null.");
        }
        if (event.getId() == null || event.getId().isBlank()) {
            throw new ValidationException("Event ID is required.");
        }
        if (event.getInvestigationId() == null || event.getInvestigationId().isBlank()) {
            throw new ValidationException("Investigation ID is required for event " + event.getId());
        }
        if (event.getName() == null || event.getName().isBlank()) {
            throw new ValidationException("Event name is required for event " + event.getId());
        }
        if (event.getTimestamp() == null) {
            throw new ValidationException("Valid ISO-8601 timestamp is required for event " + event.getId());
        }
        if (event.getSourceComponent() == null || event.getSourceComponent().isBlank()) {
            throw new ValidationException("Source component is required for event " + event.getId());
        }
        if (event.getEventType() == null) {
            throw new ValidationException("Event type is required for event " + event.getId());
        }
        if (event.getSeverity() == null) {
            throw new ValidationException("Severity is required for event " + event.getId());
        }
    }

    public List<String> detectDuplicateIds(List<Event> events) {
        Set<String> seen = new HashSet<>();
        List<String> duplicates = new ArrayList<>();
        for (Event event : events) {
            if (!seen.add(event.getId())) {
                duplicates.add(event.getId());
            }
        }
        return duplicates;
    }

    public List<Event> sortChronologically(List<Event> events) {
        List<Event> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparing(Event::getTimestamp).thenComparing(Event::getId));
        return sorted;
    }

    public List<TimeGap> findUnusualTimeGaps(List<Event> events, long thresholdSeconds) {
        List<Event> sorted = sortChronologically(events);
        List<TimeGap> gaps = new ArrayList<>();
        for (int i = 1; i < sorted.size(); i++) {
            Event prev = sorted.get(i - 1);
            Event curr = sorted.get(i);
            long diff = Duration.between(prev.getTimestamp(), curr.getTimestamp()).getSeconds();
            if (diff >= thresholdSeconds) {
                gaps.add(new TimeGap(prev.getId(), curr.getId(), diff));
            }
        }
        return gaps;
    }

    public List<Event> filterEvents(List<Event> events, EventType typeFilter, Severity minSeverity,
                                    String sourceComponentFilter, Instant fromTime, Instant toTime,
                                    String searchQuery) {
        List<Event> result = new ArrayList<>();
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
        for (Event e : events) {
            if (typeFilter != null && e.getEventType() != typeFilter) continue;
            if (minSeverity != null && e.getSeverity().getRank() < minSeverity.getRank()) continue;
            if (sourceComponentFilter != null && !sourceComponentFilter.isBlank()
                    && !e.getSourceComponent().equalsIgnoreCase(sourceComponentFilter)) continue;
            if (fromTime != null && e.getTimestamp().isBefore(fromTime)) continue;
            if (toTime != null && e.getTimestamp().isAfter(toTime)) continue;
            if (!q.isEmpty()) {
                boolean matches = e.getId().toLowerCase().contains(q)
                        || e.getName().toLowerCase().contains(q)
                        || e.getDescription().toLowerCase().contains(q)
                        || e.getSourceComponent().toLowerCase().contains(q);
                if (!matches) continue;
            }
            result.add(e);
        }
        return sortChronologically(result);
    }

    public List<Event> importFromCsv(Path csvPath, String investigationId, Set<String> existingEventIds) throws IOException {
        List<Event> imported = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> batchIds = new HashSet<>();

        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                throw new ValidationException("CSV file is empty: " + csvPath.getFileName());
            }
            List<String> headers = parseCsvLine(headerLine);
            Map<String, Integer> colIndex = new LinkedHashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                colIndex.put(headers.get(i).trim().toLowerCase(), i);
            }
            String[] requiredCols = {"id", "name", "event_type", "timestamp", "source_component", "severity"};
            for (String req : requiredCols) {
                if (!colIndex.containsKey(req)) {
                    throw new ValidationException("Missing required CSV column: '" + req + "'");
                }
            }

            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (line.isBlank()) continue;
                try {
                    List<String> cols = parseCsvLine(line);
                    String id = getCol(cols, colIndex, "id");
                    if (existingEventIds.contains(id) || !batchIds.add(id)) {
                        throw new ValidationException("Duplicate event ID '" + id + "'");
                    }
                    String name = getCol(cols, colIndex, "name");
                    EventType type = EventType.fromString(getCol(cols, colIndex, "event_type"));
                    String description = getOptionalCol(cols, colIndex, "description");
                    Instant ts = parseTimestamp(getCol(cols, colIndex, "timestamp"));
                    String component = getCol(cols, colIndex, "source_component");
                    Severity sev = Severity.fromString(getCol(cols, colIndex, "severity"));
                    String processId = getOptionalCol(cols, colIndex, "process_id");
                    String relatedRaw = getOptionalCol(cols, colIndex, "related_event_ids");
                    String componentState = getOptionalCol(cols, colIndex, "component_state");

                    Event ev = new Event(
                            id, investigationId, name, type, description, ts, component, sev,
                            processId, JsonUtil.parseStringList(relatedRaw), new LinkedHashMap<>(),
                            componentState.isBlank() ? "NOMINAL" : componentState
                    );
                    validateEvent(ev);
                    imported.add(ev);
                } catch (Exception ex) {
                    errors.add("Row " + rowNum + ": " + ex.getMessage());
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new ValidationException("CSV import rejected due to validation errors:\n" + String.join("\n", errors));
        }
        return sortChronologically(imported);
    }

    public List<Event> importFromJson(Path jsonPath, String investigationId, Set<String> existingEventIds) throws IOException {
        String content = Files.readString(jsonPath, StandardCharsets.UTF_8);
        JsonElement root;
        try {
            root = JsonParser.parseString(content);
        } catch (Exception ex) {
            throw new ValidationException("Invalid JSON syntax: " + ex.getMessage(), ex);
        }

        JsonArray array;
        if (root.isJsonArray()) {
            array = root.getAsJsonArray();
        } else if (root.isJsonObject() && root.getAsJsonObject().has("events")
                && root.getAsJsonObject().get("events").isJsonArray()) {
            array = root.getAsJsonObject().getAsJsonArray("events");
        } else {
            throw new ValidationException("JSON must be an array of events or an object containing an 'events' array.");
        }

        List<Event> imported = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> batchIds = new HashSet<>();

        for (int i = 0; i < array.size(); i++) {
            try {
                JsonObject obj = array.get(i).getAsJsonObject();
                String id = requiredJsonString(obj, "id");
                if (existingEventIds.contains(id) || !batchIds.add(id)) {
                    throw new ValidationException("Duplicate event ID '" + id + "'");
                }
                String name = requiredJsonString(obj, "name");
                EventType type = EventType.fromString(requiredJsonString(obj, "eventType", "event_type"));
                String description = optionalJsonString(obj, "description");
                Instant ts = parseTimestamp(requiredJsonString(obj, "timestamp"));
                String component = requiredJsonString(obj, "sourceComponent", "source_component");
                Severity sev = Severity.fromString(requiredJsonString(obj, "severity"));
                String processId = optionalJsonString(obj, "processId", "process_id");
                String componentState = optionalJsonString(obj, "componentState", "component_state");

                List<String> related = new ArrayList<>();
                if (obj.has("relatedEventIds") && obj.get("relatedEventIds").isJsonArray()) {
                    for (JsonElement el : obj.getAsJsonArray("relatedEventIds")) {
                        related.add(el.getAsString());
                    }
                }
                Map<String, String> metadata = new LinkedHashMap<>();
                if (obj.has("metadata") && obj.get("metadata").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("metadata").entrySet()) {
                        metadata.put(entry.getKey(), entry.getValue().getAsString());
                    }
                }

                Event ev = new Event(id, investigationId, name, type, description, ts, component, sev,
                        processId, related, metadata, componentState.isBlank() ? "NOMINAL" : componentState);
                validateEvent(ev);
                imported.add(ev);
            } catch (Exception ex) {
                errors.add("Item #" + (i + 1) + ": " + ex.getMessage());
            }
        }

        if (!errors.isEmpty()) {
            throw new ValidationException("JSON import rejected due to validation errors:\n" + String.join("\n", errors));
        }
        return sortChronologically(imported);
    }

    public void exportToCsv(Path csvPath, List<Event> events) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("id,name,event_type,description,timestamp,source_component,severity,process_id,related_event_ids,component_state\n");
        for (Event e : sortChronologically(events)) {
            sb.append(escapeCsv(e.getId())).append(',')
              .append(escapeCsv(e.getName())).append(',')
              .append(escapeCsv(e.getEventType().name())).append(',')
              .append(escapeCsv(e.getDescription())).append(',')
              .append(escapeCsv(e.getTimestamp().toString())).append(',')
              .append(escapeCsv(e.getSourceComponent())).append(',')
              .append(escapeCsv(e.getSeverity().name())).append(',')
              .append(escapeCsv(e.getProcessId())).append(',')
              .append(escapeCsv(String.join(";", e.getRelatedEventIds()))).append(',')
              .append(escapeCsv(e.getComponentState())).append('\n');
        }
        Files.writeString(csvPath, sb.toString(), StandardCharsets.UTF_8);
    }

    public Instant parseTimestamp(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("Timestamp cannot be blank.");
        }
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("Invalid ISO-8601 timestamp '" + raw + "' (expected e.g. 2026-12-03T10:15:30Z)");
        }
    }

    private List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private String escapeCsv(String value) {
        String v = value == null ? "" : value;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private String getCol(List<String> cols, Map<String, Integer> colIndex, String name) {
        Integer idx = colIndex.get(name);
        if (idx == null || idx >= cols.size()) {
            throw new ValidationException("Missing column '" + name + "'");
        }
        return cols.get(idx).trim();
    }

    private String getOptionalCol(List<String> cols, Map<String, Integer> colIndex, String name) {
        Integer idx = colIndex.get(name);
        if (idx == null || idx >= cols.size()) {
            return "";
        }
        return cols.get(idx).trim();
    }

    private String requiredJsonString(JsonObject obj, String... keys) {
        for (String key : keys) {
            if (obj.has(key) && !obj.get(key).isJsonNull()) {
                String val = obj.get(key).getAsString().trim();
                if (!val.isEmpty()) return val;
            }
        }
        throw new ValidationException("Missing required field '" + keys[0] + "'");
    }

    private String optionalJsonString(JsonObject obj, String... keys) {
        for (String key : keys) {
            if (obj.has(key) && !obj.get(key).isJsonNull()) {
                return obj.get(key).getAsString().trim();
            }
        }
        return "";
    }
}
