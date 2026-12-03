export type Severity = 'INFO' | 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type ComponentState = 'NOMINAL' | 'DEGRADED' | 'FAILED' | 'PENDING';

export type EventType =
  | 'SERVICE_START'
  | 'SERVICE_STOP'
  | 'DEPENDENCY_CHECK'
  | 'ERROR'
  | 'TIMEOUT'
  | 'RESOURCE_LOCK'
  | 'RESOURCE_RELEASE'
  | 'STATE_CHANGE'
  | 'HEARTBEAT'
  | 'CUSTOM';

export type DependencyType =
  | 'REQUIRES'
  | 'TRIGGERS'
  | 'BLOCKS'
  | 'PRECEDES'
  | 'INFERRED_CORRELATION';

export interface Investigation {
  id: string;
  title: string;
  description: string;
  category: string;
  status: 'OPEN' | 'IN_PROGRESS' | 'ANALYZED' | 'CLOSED';
  notes: string;
  createdAt: string;
  updatedAt: string;
}

export interface TraceEvent {
  id: string;
  investigationId: string;
  name: string;
  eventType: EventType;
  description: string;
  timestamp: string;
  sourceComponent: string;
  severity: Severity;
  processId: string;
  relatedEventIds: string[];
  componentState: ComponentState;
  metadata?: Record<string, string>;
}

export interface Dependency {
  id: string;
  investigationId: string;
  sourceEventId: string;
  targetEventId: string;
  dependencyType: DependencyType;
  confirmed: boolean;
  weight: number;
  label: string;
  notes: string;
}

export interface ScenarioBundle {
  investigation: Investigation;
  events: TraceEvent[];
  dependencies: Dependency[];
}

export interface Finding {
  id: string;
  ruleCode: string;
  title: string;
  targetEventId: string;
  relatedEventIds: string[];
  evidenceUsed: string;
  reasonForFlagging: string;
  confidenceScore: number;
  priorityLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  nextStep: string;
  hypothesisLabel: string;
}

export interface SimulationChange {
  id: string;
  changeType: string;
  targetId: string;
  summary: string;
}

export interface ReplayStep {
  stepNumber: number;
  phase: string;
  description: string;
  activeFindings: number;
  status: string;
}

export interface ComparisonReport {
  originalEvents: TraceEvent[];
  modifiedEvents: TraceEvent[];
  originalDependencies: Dependency[];
  modifiedDependencies: Dependency[];
  originalCycles: string[][];
  modifiedCycles: string[][];
  originalAcyclic: boolean;
  modifiedAcyclic: boolean;
  topoExplanation: string;
  originalFindings: Finding[];
  modifiedFindings: Finding[];
  resolvedFindings: Finding[];
  newFindings: Finding[];
  changes: SimulationChange[];
  originalOutcomeSummary: string;
  modifiedOutcomeSummary: string;
  replaySteps: ReplayStep[];
}

export interface SavedExperimentRun {
  id: string;
  investigationId: string;
  investigationTitle: string;
  name: string;
  hypothesisNote: string;
  timestamp: string;
  originalOutcomeSummary: string;
  modifiedOutcomeSummary: string;
  changes: SimulationChange[];
  draftSnapshot: {
    events: TraceEvent[];
    dependencies: Dependency[];
    changes: SimulationChange[];
  };
  resolvedCount: number;
  newCount: number;
  originalFindingTitles: string[];
  modifiedFindingTitles: string[];
}
