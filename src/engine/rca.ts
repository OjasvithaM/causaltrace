import { buildAndAnalyzeGraph, findAncestors } from './graph';
import { Dependency, Finding, TraceEvent } from './types';

export function sortEventsChronologically(events: TraceEvent[]): TraceEvent[] {
  return [...events].sort((a, b) => {
    const diff = Date.parse(a.timestamp) - Date.parse(b.timestamp);
    return diff !== 0 ? diff : a.id.localeCompare(b.id);
  });
}

export function evaluateRootCauseHypotheses(
  eventsRaw: TraceEvent[],
  dependencies: Dependency[],
  focusTargetEventId?: string
): Finding[] {
  const events = sortEventsChronologically(eventsRaw);
  if (events.length === 0) return [];

  const eventMap = new Map(events.map((e) => [e.id, e]));
  const graph = buildAndAnalyzeGraph(events, dependencies);

  const resolvedTarget =
    focusTargetEventId && eventMap.has(focusTargetEventId)
      ? focusTargetEventId
      : [...events]
          .reverse()
          .find(
            (e) =>
              e.severity === 'CRITICAL' ||
              e.severity === 'HIGH' ||
              e.eventType === 'ERROR' ||
              e.eventType === 'TIMEOUT' ||
              e.componentState === 'PENDING'
          )?.id ?? events[events.length - 1].id;

  const ancestors = findAncestors(graph.incoming, resolvedTarget);
  const findings: Finding[] = [];
  let seq = 1;
  const nextId = () => `FND-${String(seq++).padStart(3, '0')}`;

  // RC01: Failed, degraded, or pending upstream prerequisite
  for (const ancId of ancestors) {
    const anc = eventMap.get(ancId);
    const unrecoveredError =
      anc && (anc.eventType === 'ERROR' || anc.eventType === 'TIMEOUT') && anc.componentState !== 'NOMINAL';
    if (
      anc &&
      (anc.severity === 'CRITICAL' ||
        anc.severity === 'HIGH' ||
        unrecoveredError ||
        anc.componentState !== 'NOMINAL')
    ) {
      findings.push({
        id: nextId(),
        ruleCode: 'RC01_FAILED_PREREQUISITE',
        title: `Hypothesis: Upstream Prerequisite Issue in ${anc.sourceComponent}`,
        targetEventId: resolvedTarget,
        relatedEventIds: [anc.id, resolvedTarget],
        evidenceUsed: `Directed path from ${anc.id} (${anc.severity}, state=${anc.componentState}) to ${resolvedTarget}.`,
        reasonForFlagging:
          'Upstream prerequisite exhibited elevated severity or non-nominal component state prior to the focal outcome (rule-based score, not a guaranteed probability).',
        confidenceScore: anc.severity === 'CRITICAL' ? 0.88 : 0.76,
        priorityLevel: anc.severity === 'CRITICAL' ? 'HIGH' : 'MEDIUM',
        nextStep: `Test removing or recovering ${anc.id} in the Counterfactual Lab.`,
        hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
      });
    }
  }

  // RC06: Unresolved / PENDING outcome or missing confirmation evidence
  for (const ev of events) {
    const isUnresolved =
      ev.componentState === 'PENDING' ||
      ev.metadata?.settlement_state === 'UNRESOLVED' ||
      ev.metadata?.confirmation_evidence === 'MISSING';
    if (isUnresolved) {
      findings.push({
        id: nextId(),
        ruleCode: 'RC06_UNRESOLVED_OUTCOME',
        title: `Uncertain Evidence: Unresolved Outcome on ${ev.sourceComponent}`,
        targetEventId: ev.id,
        relatedEventIds: [ev.id],
        evidenceUsed: `Event ${ev.id} (${ev.name}) is marked state=${ev.componentState} without downstream confirmation evidence.`,
        reasonForFlagging:
          'Communication timeout or missing confirmation prevents proving final state (do not assume funds or records were deducted/modified without confirmation evidence).',
        confidenceScore: 0.72,
        priorityLevel: 'HIGH',
        nextStep: `Obtain external reconciliation/confirmation logs for ${ev.sourceComponent} before asserting final state.`,
        hypothesisLabel: 'RULE_BASED_HYPOTHESIS (Unresolved Outcome)',
      });
    }
  }

  // RC04: Cyclic dependency deadlock
  for (const cycle of graph.cycles) {
    findings.push({
      id: nextId(),
      ruleCode: 'RC04_CYCLIC_DEPENDENCY',
      title: 'Hypothesis: Cyclic Resource/Service Dependency Deadlock',
      targetEventId: resolvedTarget,
      relatedEventIds: cycle,
      evidenceUsed: `CycleDetector identified closed loop: ${cycle.join(' -> ')}.`,
      reasonForFlagging:
        'Directed cycles block complete topological ordering and indicate mutual lock or wait contention.',
      confidenceScore: 0.91,
      priorityLevel: 'HIGH',
      nextStep: 'Break one edge in the cycle inside Counterfactual Lab to verify deadlock clearance.',
      hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
    });
  }

  // RC02: Unusual temporal silence >= 25s
  for (let i = 1; i < events.length; i++) {
    const prev = events[i - 1];
    const curr = events[i];
    const gapSec = Math.round((Date.parse(curr.timestamp) - Date.parse(prev.timestamp)) / 1000);
    if (gapSec >= 25) {
      findings.push({
        id: nextId(),
        ruleCode: 'RC02_TEMPORAL_GAP',
        title: `Hypothesis: Unusual Temporal Silence (${gapSec}s gap)`,
        targetEventId: curr.id,
        relatedEventIds: [prev.id, curr.id],
        evidenceUsed: `Elapsed duration between ${prev.id} and ${curr.id} is ${gapSec}s (threshold 25s).`,
        reasonForFlagging:
          'Large telemetry silence may reflect stalled workers or dropped heartbeats; temporal gap alone does not prove causation.',
        confidenceScore: 0.67,
        priorityLevel: 'MEDIUM',
        nextStep: `Inspect heartbeats and clock sync between ${prev.id} and ${curr.id}.`,
        hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
      });
    }
  }

  // RC03: Repeated event burst
  const grouped = new Map<string, TraceEvent[]>();
  for (const ev of events) {
    const key = `${ev.sourceComponent}::${ev.eventType}`;
    const list = grouped.get(key) ?? [];
    list.push(ev);
    grouped.set(key, list);
  }
  for (const list of grouped.values()) {
    if (list.length >= 3) {
      const spanSec = Math.round(
        (Date.parse(list[list.length - 1].timestamp) - Date.parse(list[0].timestamp)) / 1000
      );
      if (spanSec <= 30) {
        findings.push({
          id: nextId(),
          ruleCode: 'RC03_REPEATED_EVENT_BURST',
          title: `Hypothesis: Repeated Event Burst on ${list[0].sourceComponent}`,
          targetEventId: list[list.length - 1].id,
          relatedEventIds: list.map((e) => e.id),
          evidenceUsed: `${list.length} ${list[0].eventType} events occurred within ${spanSec}s.`,
          reasonForFlagging: 'Rapid repetition often signals retry storms or failing probe loops.',
          confidenceScore: 0.79,
          priorityLevel: 'HIGH',
          nextStep: `Rate-limit retries on ${list[0].sourceComponent}.`,
          hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
        });
      }
    }
  }

  // RC05: Missing expected telemetry
  for (const ev of events) {
    if (ev.eventType === 'ERROR' || ev.eventType === 'SERVICE_STOP') {
      const hasPrior = events.some(
        (p) =>
          Date.parse(p.timestamp) < Date.parse(ev.timestamp) &&
          p.sourceComponent.toLowerCase() === ev.sourceComponent.toLowerCase() &&
          (p.eventType === 'HEARTBEAT' || p.eventType === 'DEPENDENCY_CHECK' || p.eventType === 'SERVICE_START')
      );
      if (!hasPrior) {
        findings.push({
          id: nextId(),
          ruleCode: 'RC05_MISSING_EXPECTED_EVENT',
          title: `Hypothesis: Missing Expected Telemetry for ${ev.sourceComponent}`,
          targetEventId: ev.id,
          relatedEventIds: [ev.id],
          evidenceUsed: `Event ${ev.id} (${ev.eventType}) had no preceding HEARTBEAT, DEPENDENCY_CHECK, or SERVICE_START from ${ev.sourceComponent}.`,
          reasonForFlagging: 'Missing expected prerequisite telemetry limits observability prior to failure.',
          confidenceScore: 0.62,
          priorityLevel: 'LOW',
          nextStep: `Verify startup and heartbeat logging on ${ev.sourceComponent}.`,
          hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
        });
      }
    }
  }

  // RC07: Reverse chronology dependency edge
  const depSuspicious = graph.suspiciousEdgeIds;
  for (const dep of dependencies) {
    if (!depSuspicious.includes(dep.id)) continue;
    const src = eventMap.get(dep.sourceEventId);
    const tgt = eventMap.get(dep.targetEventId);
    if (src && tgt && Date.parse(src.timestamp) > Date.parse(tgt.timestamp)) {
      findings.push({
        id: nextId(),
        ruleCode: 'RC07_REVERSE_CHRONOLOGY_DEP',
        title: `Hypothesis: Timestamp Inversion on Dependency ${dep.id}`,
        targetEventId: tgt.id,
        relatedEventIds: [src.id, tgt.id],
        evidenceUsed: `Dependency ${src.id} -> ${tgt.id} has source timestamp ${src.timestamp} after target timestamp ${tgt.timestamp}.`,
        reasonForFlagging: 'Clock drift across distributed hosts or mis-specified dependency direction.',
        confidenceScore: 0.74,
        priorityLevel: 'MEDIUM',
        nextStep: 'Adjust event timestamp in Counterfactual Lab or reverse dependency direction.',
        hypothesisLabel: 'RULE_BASED_HYPOTHESIS',
      });
    }
  }

  return findings.sort((a, b) => b.confidenceScore - a.confidenceScore);
}
