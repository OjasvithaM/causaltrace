import { BUILT_IN_SCENARIOS } from './scenarios';
import { Dependency, SavedExperimentRun, ScenarioBundle, TraceEvent } from './types';

export const WORKSPACE_STORAGE_KEY = 'causaltrace_workbench_state_v2';

export interface PersistedWorkspaceState {
  seededDefaultVersion: number;
  scenarios: ScenarioBundle[];
  experimentRuns: SavedExperimentRun[];
}

function cloneBundle(b: ScenarioBundle): ScenarioBundle {
  return {
    investigation: { ...b.investigation },
    events: b.events.map((e) => ({
      ...e,
      relatedEventIds: [...e.relatedEventIds],
      metadata: e.metadata ? { ...e.metadata } : undefined,
    })),
    dependencies: b.dependencies.map((d) => ({ ...d })),
  };
}

export function createInitialWorkspaceState(): PersistedWorkspaceState {
  return {
    seededDefaultVersion: 2,
    scenarios: BUILT_IN_SCENARIOS.map(cloneBundle),
    experimentRuns: [],
  };
}

export function loadWorkspaceState(storage?: Pick<Storage, 'getItem'>): PersistedWorkspaceState {
  const store = storage ?? (typeof window !== 'undefined' ? window.localStorage : undefined);
  if (!store) return createInitialWorkspaceState();
  try {
    const raw = store.getItem(WORKSPACE_STORAGE_KEY);
    if (!raw) return createInitialWorkspaceState();
    const parsed = JSON.parse(raw) as Partial<PersistedWorkspaceState>;
    const existingScenarios = Array.isArray(parsed.scenarios) ? parsed.scenarios.map(cloneBundle) : [];
    const existingRuns = Array.isArray(parsed.experimentRuns) ? parsed.experimentRuns : [];

    // Safely migrate if default v2 scenarios haven't been seeded yet, without overwriting user records
    if ((parsed.seededDefaultVersion ?? 0) < 2) {
      const merged = restoreMissingDefaults(existingScenarios);
      return {
        seededDefaultVersion: 2,
        scenarios: merged,
        experimentRuns: existingRuns,
      };
    }

    return {
      seededDefaultVersion: 2,
      scenarios: existingScenarios.length > 0 ? existingScenarios : BUILT_IN_SCENARIOS.map(cloneBundle),
      experimentRuns: existingRuns,
    };
  } catch {
    return createInitialWorkspaceState();
  }
}

export function saveWorkspaceState(
  state: PersistedWorkspaceState,
  storage?: Pick<Storage, 'setItem'>
): void {
  const store = storage ?? (typeof window !== 'undefined' ? window.localStorage : undefined);
  if (!store) return;
  try {
    store.setItem(WORKSPACE_STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Ignore storage quota errors silently
  }
}

export function restoreMissingDefaults(existingScenarios: ScenarioBundle[]): ScenarioBundle[] {
  const existingIds = new Set(existingScenarios.map((s) => s.investigation.id));
  const missingDefaults = BUILT_IN_SCENARIOS.filter((b) => !existingIds.has(b.investigation.id)).map(cloneBundle);
  return [...existingScenarios, ...missingDefaults];
}

export function validateEventInput(
  ev: Pick<TraceEvent, 'id' | 'name' | 'sourceComponent' | 'timestamp'>,
  existingEventIds: string[],
  ignoreEventId?: string
): string | null {
  const trimmedId = ev.id.trim();
  if (!trimmedId) return 'Event ID is required.';
  if (!ev.name.trim()) return `Event '${trimmedId}' requires a descriptive name.`;
  if (!ev.sourceComponent.trim()) return `Event '${trimmedId}' requires a component/service name.`;
  if (Number.isNaN(Date.parse(ev.timestamp))) {
    return `Event '${trimmedId}' has an invalid ISO-8601 timestamp (${ev.timestamp || 'empty'}).`;
  }
  const duplicate = existingEventIds.some((id) => id.toLowerCase() === trimmedId.toLowerCase() && id !== ignoreEventId);
  if (duplicate) {
    return `Duplicate Event ID '${trimmedId}'. Each event in an investigation must have a unique ID.`;
  }
  return null;
}

export function validateDependencyInput(
  dep: Pick<Dependency, 'sourceEventId' | 'targetEventId'>,
  validEventIds: string[]
): string | null {
  if (!dep.sourceEventId || !dep.targetEventId) {
    return 'Both source and target events are required for a dependency.';
  }
  if (dep.sourceEventId === dep.targetEventId) {
    return `Self-dependency (${dep.sourceEventId} -> ${dep.targetEventId}) is not allowed.`;
  }
  const validSet = new Set(validEventIds);
  if (!validSet.has(dep.sourceEventId)) {
    return `Dependency source event '${dep.sourceEventId}' does not exist in this investigation.`;
  }
  if (!validSet.has(dep.targetEventId)) {
    return `Dependency target event '${dep.targetEventId}' does not exist in this investigation.`;
  }
  return null;
}

export function validateInvestigationDraft(params: {
  title: string;
  description: string;
  domain: string;
  events: TraceEvent[];
  dependencies: Dependency[];
}): string | null {
  if (!params.title.trim()) return 'Investigation title is required.';
  if (!params.description.trim()) return 'Investigation description is required.';
  if (!params.domain.trim()) return 'Domain is required (e.g. E-commerce, Education, Banking, or custom).';
  if (params.events.length === 0) return 'Add at least one event to create an investigation.';

  const seenIds: string[] = [];
  for (const ev of params.events) {
    const err = validateEventInput(ev, seenIds);
    if (err) return err;
    seenIds.push(ev.id.trim());
  }

  for (const dep of params.dependencies) {
    const err = validateDependencyInput(dep, seenIds);
    if (err) return err;
  }

  return null;
}
