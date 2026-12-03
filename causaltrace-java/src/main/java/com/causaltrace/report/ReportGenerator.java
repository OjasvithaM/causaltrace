package com.causaltrace.report;

import com.causaltrace.engine.DependencyAnalysisEngine;
import com.causaltrace.engine.EventProcessingEngine;
import com.causaltrace.model.Dependency;
import com.causaltrace.model.Event;
import com.causaltrace.model.Finding;
import com.causaltrace.model.Investigation;
import com.causaltrace.model.SimulationRun;
import com.causaltrace.util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates structured investigation reports in CSV, JSON, and printable HTML formats
 * containing all 10 required sections derived strictly from persisted investigation records.
 */
public class ReportGenerator {

    private final EventProcessingEngine eventEngine = new EventProcessingEngine();
    private final DependencyAnalysisEngine dependencyEngine = new DependencyAnalysisEngine();

    public String buildHtmlReport(Investigation investigation,
                                  List<Event> rawEvents,
                                  List<Dependency> dependencies,
                                  List<Finding> findings,
                                  List<SimulationRun> simulationRuns) {
        List<Event> events = eventEngine.sortChronologically(rawEvents);
        DependencyAnalysisEngine.GraphSummary graphSummary = dependencyEngine.analyze(events, dependencies);
        Instant generatedAt = Instant.now();

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'/>")
            .append("<title>CausalTrace Report - ").append(esc(investigation.getTitle())).append("</title>")
            .append("<style>")
            .append("body{font-family:Segoe UI,Arial,sans-serif;background:#0f172a;color:#e2e8f0;margin:32px;line-height:1.5;}")
            .append("h1,h2{color:#38bdf8;border-bottom:1px solid #334155;padding-bottom:6px;}")
            .append(".card{background:#1e293b;border:1px solid #334155;border-radius:8px;padding:16px;margin-bottom:18px;}")
            .append("table{width:100%;border-collapse:collapse;margin-top:8px;font-size:13px;}")
            .append("th,td{border:1px solid #334155;padding:8px;text-align:left;}")
            .append("th{background:#0b1120;color:#93c5fd;}")
            .append(".muted{color:#94a3b8;font-size:13px;}")
            .append("@media print{body{background:#fff;color:#111;} .card{border-color:#ccc;background:#fff;} th{background:#eee;color:#111;}}")
            .append("</style></head><body>");

        // 1 & 2. Overview & ID
        html.append("<h1>CausalTrace Investigation Report</h1>")
            .append("<div class='card'><h2>1. Investigation Overview &amp; 2. Investigation ID</h2>")
            .append("<p><strong>Investigation ID:</strong> ").append(esc(investigation.getId())).append("</p>")
            .append("<p><strong>Title:</strong> ").append(esc(investigation.getTitle())).append("</p>")
            .append("<p><strong>Category:</strong> ").append(esc(investigation.getCategory()))
            .append(" &nbsp;|&nbsp; <strong>Status:</strong> ").append(esc(investigation.getStatus().getDisplayName())).append("</p>")
            .append("<p><strong>Description:</strong> ").append(esc(investigation.getDescription())).append("</p>")
            .append("<p><strong>Analyst Notes:</strong> ").append(esc(investigation.getNotes())).append("</p></div>");

        // 3. Event Summary
        html.append("<div class='card'><h2>3. Event Summary (").append(events.size()).append(" events)</h2><table>")
            .append("<tr><th>ID</th><th>Timestamp</th><th>Name</th><th>Type</th><th>Component</th><th>Severity</th><th>State</th></tr>");
        for (Event e : events) {
            html.append("<tr><td>").append(esc(e.getId())).append("</td><td>").append(esc(e.getTimestamp().toString()))
                .append("</td><td>").append(esc(e.getName())).append("</td><td>").append(esc(e.getEventType().name()))
                .append("</td><td>").append(esc(e.getSourceComponent())).append("</td><td>").append(esc(e.getSeverity().name()))
                .append("</td><td>").append(esc(e.getComponentState())).append("</td></tr>");
        }
        html.append("</table></div>");

        // 4. Timeline Analysis
        List<EventProcessingEngine.TimeGap> gaps = eventEngine.findUnusualTimeGaps(events, 25);
        html.append("<div class='card'><h2>4. Timeline Analysis</h2>")
            .append("<p>Chronological span: ").append(events.isEmpty() ? "N/A"
                    : esc(events.get(0).getTimestamp() + " to " + events.get(events.size() - 1).getTimestamp()))
            .append("</p><p>Detected unusual temporal gaps (&ge;25s): ").append(gaps.size()).append("</p></div>");

        // 5 & 6. Dependency Graph & Causal Tree Summary
        html.append("<div class='card'><h2>5. Dependency Graph Summary &amp; 6. Causal Tree Summary</h2>")
            .append("<p><strong>Total Edges:</strong> ").append(dependencies.size())
            .append(" (Confirmed: ").append(graphSummary.confirmedEdgeCount())
            .append(", Inferred Hypotheses: ").append(graphSummary.inferredEdgeCount()).append(")</p>")
            .append("<p><strong>Cycles Detected:</strong> ").append(graphSummary.cycles().size()).append("</p>")
            .append("<p><strong>Topological Ordering Status:</strong> ").append(esc(graphSummary.topologicalResult().explanation())).append("</p></div>");

        // 7. Root Cause Hypotheses
        html.append("<div class='card'><h2>7. Root Cause Hypotheses (Rule-Based)</h2><table>")
            .append("<tr><th>Rule</th><th>Title</th><th>Confidence</th><th>Priority</th><th>Evidence &amp; Rationale</th></tr>");
        for (Finding f : findings) {
            html.append("<tr><td>").append(esc(f.getRuleCode())).append("</td><td>").append(esc(f.getTitle()))
                .append("</td><td>").append(String.format("%.0f%%", f.getConfidenceScore() * 100))
                .append("</td><td>").append(esc(f.getPriorityLevel()))
                .append("</td><td>").append(esc(f.getEvidenceUsed())).append(" — ").append(esc(f.getReasonForFlagging())).append("</td></tr>");
        }
        html.append("</table></div>");

        // 8. Counterfactual Experiment Results
        html.append("<div class='card'><h2>8. Counterfactual Experiment Results (").append(simulationRuns.size()).append(" runs)</h2>");
        if (simulationRuns.isEmpty()) {
            html.append("<p class='muted'>No counterfactual experiments recorded for this investigation yet.</p>");
        } else {
            html.append("<table><tr><th>Run ID</th><th>Name</th><th>Original Outcome</th><th>Modified Outcome</th></tr>");
            for (SimulationRun r : simulationRuns) {
                html.append("<tr><td>").append(esc(r.getId())).append("</td><td>").append(esc(r.getName()))
                    .append("</td><td>").append(esc(r.getOriginalOutcomeSummary())).append("</td><td>")
                    .append(esc(r.getModifiedOutcomeSummary())).append("</td></tr>");
            }
            html.append("</table>");
        }
        html.append("</div>");

        // 9 & 10. Conclusions & Timestamp
        html.append("<div class='card'><h2>9. Conclusions &amp; 10. Investigation Timestamp</h2>")
            .append("<p>All findings represent transparent, rule-based hypotheses derived from observed events and dependencies; temporal sequence alone does not prove causation. Controlled counterfactual simulations provide comparative evidence under explicit rule assumptions.</p>")
            .append("<p class='muted'>Report generated at: ").append(esc(generatedAt.toString())).append("</p></div></body></html>");
        return html.toString();
    }

    public void exportHtmlReport(Path outputPath, Investigation inv, List<Event> events,
                                 List<Dependency> deps, List<Finding> findings, List<SimulationRun> runs) throws IOException {
        Files.writeString(outputPath, buildHtmlReport(inv, events, deps, findings, runs), StandardCharsets.UTF_8);
    }

    public void exportJsonReport(Path outputPath, Investigation inv, List<Event> events,
                                 List<Dependency> deps, List<Finding> findings, List<SimulationRun> runs) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("investigation", inv);
        payload.put("generatedAt", Instant.now().toString());
        payload.put("events", eventEngine.sortChronologically(events));
        payload.put("dependencies", deps);
        payload.put("findings", findings);
        payload.put("simulationRuns", runs);
        Files.writeString(outputPath, JsonUtil.toJson(payload), StandardCharsets.UTF_8);
    }

    public void exportCsvReport(Path outputPath, Investigation inv, List<Event> events, List<Finding> findings) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("section,id,title_or_name,type_or_rule,component_or_priority,timestamp_or_confidence,details\n");
        for (Event e : eventEngine.sortChronologically(events)) {
            sb.append("EVENT,").append(csv(e.getId())).append(',').append(csv(e.getName())).append(',')
              .append(csv(e.getEventType().name())).append(',').append(csv(e.getSourceComponent())).append(',')
              .append(csv(e.getTimestamp().toString())).append(',').append(csv(e.getDescription())).append('\n');
        }
        for (Finding f : findings) {
            sb.append("HYPOTHESIS,").append(csv(f.getId())).append(',').append(csv(f.getTitle())).append(',')
              .append(csv(f.getRuleCode())).append(',').append(csv(f.getPriorityLevel())).append(',')
              .append(String.format("%.2f", f.getConfidenceScore())).append(',').append(csv(f.getEvidenceUsed())).append('\n');
        }
        Files.writeString(outputPath, sb.toString(), StandardCharsets.UTF_8);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private String csv(String s) {
        String v = s == null ? "" : s;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
