import { buildAndAnalyzeGraph } from './graph';
import { evaluateRootCauseHypotheses, sortEventsChronologically } from './rca';
import {
  ComparisonReport,
  ComponentState,
  Dependency,
  Finding,
  ReplayStep,
  SimulationChange,
  TraceEvent,
} from './types';

export interface CounterfactualDraft {
  events: TraceEvent[];
  dependencies: Dependency[];
  changes: SimulationChange[];
}

export function createCounterfactualDraft(events: TraceEvent[], dependencies: Dependency[]): CounterfactualDraft {
  return {
    events: events.map((e) => ({
      ...e,
      relatedEventIds: [...e.relatedEventIds],
      metadata: e.metadata ? { ...e.metadata } : undefined,
    })),
    dependencies: dependencies.map((d) => ({ ...d })),
    changes: [],
  };
}

export function applyRemoveEvent(draft: CounterfactualDraft, eventId: string): CounterfactualDraft {
  const target = draft.events.find((e) => e.id === eventId);
  if (!target) return draft;
  const remainingDeps = draft.dependencies.filter(
    (d) => d.sourceEventId !== eventId && d.targetEventId !== eventId
  );
  const removedDepsCount = draft.dependencies.length - remainingDeps.length;
  return {
    events: draft.events.filter((e) => e.id !== eventId),
    dependencies: remainingDeps,
    changes: [
      ...draft.changes,
      {
        id: `CHG-${draft.changes.length + 1}`,
        changeType: 'REMOVE_EVENT',
        targetId: eventId,
        summary: `Removed event ${eventId} (${target.name}) and ${removedDepsCount} linked dependency edge(s).`,
      },
    ],
  };
}

export function applyRemoveDependency(draft: CounterfactualDraft, depId: string): CounterfactualDraft {
  const target = draft.dependencies.find((d) => d.id === depId);
  if (!target) return draft;
  return {
    ...draft,
    dependencies: draft.dependencies.filter((d) => d.id !== depId),
    changes: [
      ...draft.changes,
      {
        id: `CHG-${draft.changes.length + 1}`,
        changeType: 'REMOVE_DEPENDENCY',
        targetId: depId,
        summary: `Removed dependency ${depId} (${target.sourceEventId} -> ${target.targetEventId}).`,
      },
    ],
  };
}

export function applyShiftTimestamp(draft: CounterfactualDraft, eventId: string, deltaSeconds: number): CounterfactualDraft {
  const target = draft.events.find((e) => e.id === eventId);
  if (!target) return draft;
  const updatedIso = new Date(Date.parse(target.timestamp) + deltaSeconds * 1000).toISOString();
  return {
    ...draft,
    events: draft.events.map((e) => (e.id === eventId ? { ...e, timestamp: updatedIso } : e)),
    changes: [
      ...draft.changes,
      {
        id: `CHG-${draft.changes.length + 1}`,
        changeType: 'MODIFY_TIMESTAMP',
        targetId: eventId,
        summary: `Shifted timestamp of ${eventId} by ${deltaSeconds}s to ${updatedIso}.`,
      },
    ],
  };
}

export function applySetComponentState(
  draft: CounterfactualDraft,
  componentName: string,
  state: ComponentState
): CounterfactualDraft {
  let count = 0;
  const updatedEvents = draft.events.map((e) => {
    if (e.sourceComponent === componentName) {
      count++;
      const nextMeta = e.metadata ? { ...e.metadata } : undefined;
      if (state === 'NOMINAL' && nextMeta) {
        if (nextMeta.settlement_state === 'UNRESOLVED') {
          nextMeta.settlement_state = 'CONFIRMED_IN_SIMULATION';
        }
        if (nextMeta.confirmation_evidence === 'MISSING') {
          nextMeta.confirmation_evidence = 'CONFIRMED_IN_SIMULATION';
        }
      }
      return {
        ...e,
        componentState: state,
        metadata: nextMeta,
        severity:
          state === 'NOMINAL' && (e.severity === 'CRITICAL' || e.severity === 'HIGH')
            ? ('INFO' as const)
            : state === 'FAILED'
            ? ('CRITICAL' as const)
            : state === 'DEGRADED' || state === 'PENDING'
            ? ('HIGH' as const)
            : e.severity,
      };
    }
    return e;
  });
  return {
    ...draft,
    events: updatedEvents,
    changes: [
      ...draft.changes,
      {
        id: `CHG-${draft.changes.length + 1}`,
        changeType: 'CHANGE_COMPONENT_STATE',
        targetId: componentName,
        summary: `Set component '${componentName}' state to ${state} across ${count} event(s).`,
      },
    ],
  };
}

export function applyRecoverComponent(draft: CounterfactualDraft, componentName: string): CounterfactualDraft {
  return applySetComponentState(draft, componentName, 'NOMINAL');
}

function signature(f: Finding): string {
  return `${f.ruleCode}::${f.title}::${f.targetEventId}`;
}

export function runCounterfactualComparison(
  originalEvents: TraceEvent[],
  originalDependencies: Dependency[],
  draft: CounterfactualDraft,
  focusTargetEventId?: string
): ComparisonReport {
  const origSorted = sortEventsChronologically(originalEvents);
  const modSorted = sortEventsChronologically(draft.events);

  const origGraph = buildAndAnalyzeGraph(origSorted, originalDependencies);
  const modGraph = buildAndAnalyzeGraph(modSorted, draft.dependencies);

  const origFindings = evaluateRootCauseHypotheses(origSorted, originalDependencies, focusTargetEventId);
  const modFindings = evaluateRootCauseHypotheses(modSorted, draft.dependencies, focusTargetEventId);

  const modSigs = new Set(modFindings.map(signature));
  const origSigs = new Set(origFindings.map(signature));

  const resolvedFindings = origFindings.filter((f) => !modSigs.has(signature(f)));
  const newFindings = modFindings.filter((f) => !origSigs.has(signature(f)));

  const origElevated = origSorted.filter((e) => e.severity === 'HIGH' || e.severity === 'CRITICAL').length;
  const modElevated = modSorted.filter((e) => e.severity === 'HIGH' || e.severity === 'CRITICAL').length;

  const originalOutcomeSummary = `Events=${origSorted.length}, High/Critical=${origElevated}, Cycles=${origGraph.cycles.length}, DAG=${origGraph.acyclic ? 'YES' : 'NO'}, Hypotheses=${origFindings.length}`;
  const modifiedOutcomeSummary = `Events=${modSorted.length}, High/Critical=${modElevated}, Cycles=${modGraph.cycles.length}, DAG=${modGraph.acyclic ? 'YES' : 'NO'}, Hypotheses=${modFindings.length}`;

  const replaySteps: ReplayStep[] = [
    {
      stepNumber: 1,
      phase: 'Baseline Snapshot',
      description: `Evaluated original investigation with ${origFindings.length} rule-based hypothesis finding(s).`,
      activeFindings: origFindings.length,
      status: 'ORIGINAL',
    },
    ...draft.changes.map((c, idx) => ({
      stepNumber: idx + 2,
      phase: 'Perturbation Applied',
      description: c.summary,
      activeFindings: origFindings.length,
      status: 'MODIFIED',
    })),
    {
      stepNumber: draft.changes.length + 2,
      phase: 'Graph & Chronology Recalculation',
      description: `Rebuilt directed dependency graph (${modGraph.acyclic ? 'Acyclic DAG' : 'Cycle Detected'}).`,
      activeFindings: modFindings.length,
      status: 'RECOMPUTED',
    },
    {
      stepNumber: draft.changes.length + 3,
      phase: 'Counterfactual Outcome Comparison',
      description: `Resolved ${resolvedFindings.length} original hypothesis(es); introduced ${newFindings.length} new hypothesis(es).`,
      activeFindings: modFindings.length,
      status: resolvedFindings.length > newFindings.length ? 'IMPROVED' : 'CHANGED',
    },
  ];

  return {
    originalEvents: origSorted,
    modifiedEvents: modSorted,
    originalDependencies,
    modifiedDependencies: draft.dependencies,
    originalCycles: origGraph.cycles,
    modifiedCycles: modGraph.cycles,
    originalAcyclic: origGraph.acyclic,
    modifiedAcyclic: modGraph.acyclic,
    topoExplanation: modGraph.topoExplanation,
    originalFindings: origFindings,
    modifiedFindings: modFindings,
    resolvedFindings,
    newFindings,
    changes: draft.changes,
    originalOutcomeSummary,
    modifiedOutcomeSummary,
    replaySteps,
  };
}
