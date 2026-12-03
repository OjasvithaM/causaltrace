import React, { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertCircle,
  Code2,
  Download,
  FileText,
  FlaskConical,
  FolderKanban,
  GitBranch,
  History,
  Info,
  LayoutDashboard,
  ListFilter,
  Network,
  Pencil,
  Plus,
  RotateCcw,
  Trash2,
} from 'lucide-react';
import { buildAndAnalyzeGraph, findShortestPath, runBfs, runDfs } from './engine/graph';
import { evaluateRootCauseHypotheses, sortEventsChronologically } from './engine/rca';
import {
  applyRemoveDependency,
  applyRemoveEvent,
  applySetComponentState,
  applyShiftTimestamp,
  CounterfactualDraft,
  createCounterfactualDraft,
  runCounterfactualComparison,
} from './engine/counterfactual';
import {
  loadWorkspaceState,
  restoreMissingDefaults,
  saveWorkspaceState,
  validateDependencyInput,
  validateEventInput,
} from './engine/storage';
import {
  ComponentState,
  DependencyType,
  EventType,
  SavedExperimentRun,
  ScenarioBundle,
  Severity,
  TraceEvent,
} from './engine/types';
import { TimelineSvg } from './components/TimelineSvg';
import { CausalTreeSvg } from './components/CausalTreeSvg';
import { DependencyGraphSvg } from './components/DependencyGraphSvg';
import { JavaSourceExplorer } from './components/JavaSourceExplorer';
import { ArchitectureDocsView } from './components/ArchitectureDocsView';
import { CreateInvestigationModal } from './components/CreateInvestigationModal';
import { ExperimentHistoryView } from './components/ExperimentHistoryView';
import { ConfirmDialog } from './components/ConfirmDialog';

type NavSection =
  | 'overview'
  | 'investigations'
  | 'events'
  | 'timeline-tree'
  | 'graph-rca'
  | 'counterfactual'
  | 'history'
  | 'java-source'
  | 'docs';

const NAV_ITEMS: { key: NavSection; label: string; icon: React.ComponentType<{ className?: string }> }[] = [
  { key: 'overview', label: 'Overview', icon: LayoutDashboard },
  { key: 'investigations', label: 'Investigations', icon: FolderKanban },
  { key: 'events', label: 'Event Explorer', icon: ListFilter },
  { key: 'timeline-tree', label: 'Timeline & Causal Tree', icon: GitBranch },
  { key: 'graph-rca', label: 'Dependency Graph & RCA', icon: Network },
  { key: 'counterfactual', label: 'Counterfactual Lab', icon: FlaskConical },
  { key: 'history', label: 'Experiment History', icon: History },
  { key: 'java-source', label: 'Java Source Code', icon: Code2 },
  { key: 'docs', label: 'Architecture & UML', icon: FileText },
];

type PendingConfirm =
  | { type: 'delete-investigation'; scenario: ScenarioBundle }
  | { type: 'delete-event'; event: TraceEvent }
  | { type: 'delete-experiment'; run: SavedExperimentRun }
  | null;

export default function App() {
  const [initialWorkspace] = useState(() => loadWorkspaceState());
  const [scenarios, setScenarios] = useState<ScenarioBundle[]>(initialWorkspace.scenarios);
  const [savedRuns, setSavedRuns] = useState<SavedExperimentRun[]>(initialWorkspace.experimentRuns);
  const [activeScenarioId, setActiveScenarioId] = useState<string>(
    initialWorkspace.scenarios[0]?.investigation.id ?? ''
  );
  const [activeNav, setActiveNav] = useState<NavSection>('overview');

  // Create / Edit Investigation modal
  const [creatorOpen, setCreatorOpen] = useState(false);
  const [editingScenario, setEditingScenario] = useState<ScenarioBundle | null>(null);
  const [launchNotice, setLaunchNotice] = useState<string | null>(null);
  const [confirmState, setConfirmState] = useState<PendingConfirm>(null);

  // Explorer filters & event form
  const [searchQuery, setSearchQuery] = useState('');
  const [severityFilter, setSeverityFilter] = useState<string>('ALL');
  const [stateFilter, setStateFilter] = useState<string>('ALL');
  const [editingEventId, setEditingEventId] = useState<string | null>(null);
  const [newEventId, setNewEventId] = useState('');
  const [newEventName, setNewEventName] = useState('');
  const [newEventComp, setNewEventComp] = useState('');
  const [newEventType, setNewEventType] = useState<EventType>('ERROR');
  const [newEventSeverity, setNewEventSeverity] = useState<Severity>('HIGH');
  const [newEventState, setNewEventState] = useState<ComponentState>('FAILED');
  const [newEventTime, setNewEventTime] = useState('2026-12-01T10:15:30Z');
  const [formError, setFormError] = useState<string | null>(null);

  // Dependency form in Event Explorer
  const [newDepSource, setNewDepSource] = useState('');
  const [newDepTarget, setNewDepTarget] = useState('');
  const [newDepType, setNewDepType] = useState<DependencyType>('TRIGGERS');
  const [newDepConfirmed, setNewDepConfirmed] = useState(true);

  // Timeline / Tree / Graph selection
  const [selectedEvent, setSelectedEvent] = useState<TraceEvent | null>(null);
  const [focalEventId, setFocalEventId] = useState<string>('');
  const [algoStartId, setAlgoStartId] = useState<string>('');
  const [algoEndId, setAlgoEndId] = useState<string>('');
  const [highlightedPath, setHighlightedPath] = useState<string[]>([]);
  const [algoOutput, setAlgoOutput] = useState<string>('');
  const [showGlossary, setShowGlossary] = useState(false);

  // Counterfactual Lab state
  const [draftsByScenario, setDraftsByScenario] = useState<Record<string, CounterfactualDraft>>({});
  const [cfEventId, setCfEventId] = useState<string>('');
  const [cfDepId, setCfDepId] = useState<string>('');
  const [cfComponent, setCfComponent] = useState<string>('');
  const [cfTargetState, setCfTargetState] = useState<ComponentState>('NOMINAL');
  const [cfShiftSec, setCfShiftSec] = useState<string>('-10');
  const [cfRunName, setCfRunName] = useState<string>('Counterfactual Experiment #1');
  const [cfSavedMessage, setCfSavedMessage] = useState<string | null>(null);
  const [replayIndex, setReplayIndex] = useState<number>(0);

  // Persist workspace to localStorage whenever scenarios or runs change
  useEffect(() => {
    saveWorkspaceState({
      seededDefaultVersion: 2,
      scenarios,
      experimentRuns: savedRuns,
    });
  }, [scenarios, savedRuns]);

  const activeBundle = useMemo(
    () => scenarios.find((s) => s.investigation.id === activeScenarioId) ?? scenarios[0],
    [scenarios, activeScenarioId]
  );

  const sortedEvents = useMemo(
    () => (activeBundle ? sortEventsChronologically(activeBundle.events) : []),
    [activeBundle]
  );

  const graphAnalysis = useMemo(
    () => buildAndAnalyzeGraph(sortedEvents, activeBundle?.dependencies ?? []),
    [sortedEvents, activeBundle]
  );

  const resolvedFocalId = useMemo(() => {
    if (focalEventId && sortedEvents.some((e) => e.id === focalEventId)) return focalEventId;
    return sortedEvents[sortedEvents.length - 1]?.id ?? '';
  }, [focalEventId, sortedEvents]);

  const findings = useMemo(
    () => evaluateRootCauseHypotheses(sortedEvents, activeBundle?.dependencies ?? [], resolvedFocalId),
    [sortedEvents, activeBundle, resolvedFocalId]
  );

  const nonNominalEvents = useMemo(
    () => sortedEvents.filter((e) => e.componentState !== 'NOMINAL'),
    [sortedEvents]
  );

  const unresolvedFindings = useMemo(
    () => findings.filter((f) => f.ruleCode === 'RC06_UNRESOLVED_OUTCOME'),
    [findings]
  );

  const filteredEvents = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return sortedEvents.filter((e) => {
      if (severityFilter !== 'ALL' && e.severity !== severityFilter) return false;
      if (stateFilter !== 'ALL' && e.componentState !== stateFilter) return false;
      if (q) {
        return (
          e.id.toLowerCase().includes(q) ||
          e.name.toLowerCase().includes(q) ||
          e.sourceComponent.toLowerCase().includes(q) ||
          e.description.toLowerCase().includes(q)
        );
      }
      return true;
    });
  }, [sortedEvents, searchQuery, severityFilter, stateFilter]);

  const activeDraft = useMemo(
    () =>
      draftsByScenario[activeBundle?.investigation.id ?? ''] ??
      createCounterfactualDraft(activeBundle?.events ?? [], activeBundle?.dependencies ?? []),
    [draftsByScenario, activeBundle]
  );

  const comparison = useMemo(
    () =>
      runCounterfactualComparison(
        activeBundle?.events ?? [],
        activeBundle?.dependencies ?? [],
        activeDraft,
        resolvedFocalId
      ),
    [activeBundle, activeDraft, resolvedFocalId]
  );

  const handleScenarioSwitch = (id: string) => {
    setActiveScenarioId(id);
    setSelectedEvent(null);
    setFocalEventId('');
    setHighlightedPath([]);
    setAlgoOutput('');
    setReplayIndex(0);
    setLaunchNotice(null);
    setCfSavedMessage(null);
    setEditingEventId(null);
    setFormError(null);
  };

  const handleLaunchInvestigation = (bundle: ScenarioBundle, targetTab: NavSection = 'overview') => {
    const ordered = sortEventsChronologically(bundle.events);
    const graph = buildAndAnalyzeGraph(ordered, bundle.dependencies);
    const autoFindings = evaluateRootCauseHypotheses(ordered, bundle.dependencies);
    const flaggedComponents = Array.from(
      new Set(ordered.filter((e) => e.componentState !== 'NOMINAL').map((e) => e.sourceComponent))
    );
    const pendingCount = ordered.filter((e) => e.componentState === 'PENDING').length;

    setActiveScenarioId(bundle.investigation.id);
    setSelectedEvent(null);
    setFocalEventId(ordered[ordered.length - 1]?.id ?? '');
    setHighlightedPath([]);
    setAlgoOutput('');
    setReplayIndex(0);
    setActiveNav(targetTab);
    setLaunchNotice(
      `Investigation "${bundle.investigation.title}" launched: ${ordered.length} events ordered chronologically, ` +
        `${graph.acyclic ? 'valid acyclic DAG' : `${graph.cycles.length} cycle(s) detected`}, ` +
        `${autoFindings.length} rule-based hypothesis(es) generated` +
        (flaggedComponents.length > 0 ? `, flagged components: ${flaggedComponents.join(', ')}` : '') +
        (pendingCount > 0 ? ` (${pendingCount} unresolved/pending outcome flagged for missing confirmation evidence)` : '') +
        '.'
    );
  };

  const handleSaveModalScenario = (bundle: ScenarioBundle, launchImmediately: boolean) => {
    setScenarios((prev) => {
      const exists = prev.some((s) => s.investigation.id === bundle.investigation.id);
      if (exists) {
        return prev.map((s) => (s.investigation.id === bundle.investigation.id ? bundle : s));
      }
      return [bundle, ...prev];
    });
    setDraftsByScenario((prev) => {
      const copy = { ...prev };
      delete copy[bundle.investigation.id];
      return copy;
    });
    setCreatorOpen(false);
    setEditingScenario(null);
    setActiveScenarioId(bundle.investigation.id);

    if (launchImmediately) {
      handleLaunchInvestigation(bundle, 'overview');
    } else {
      setLaunchNotice(`Saved investigation "${bundle.investigation.title}". Click Launch Investigation to run full analysis.`);
    }
  };

  const handleRestoreDefaults = () => {
    setScenarios((prev) => restoreMissingDefaults(prev));
    setLaunchNotice('Restored any missing default scenarios without modifying or duplicating your custom investigations.');
  };

  const handleAddOrUpdateEvent = (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeBundle) return;

    const candidateId =
      (newEventId.trim() || `EVT-U${String(sortedEvents.length + 1).padStart(2, '0')}`).trim();
    const candidate: TraceEvent = {
      id: candidateId,
      investigationId: activeBundle.investigation.id,
      name: newEventName.trim(),
      eventType: newEventType,
      description: `Manually ${editingEventId ? 'updated' : 'added'} event in CausalTrace investigation explorer.`,
      timestamp: newEventTime.trim(),
      sourceComponent: newEventComp.trim(),
      severity: newEventSeverity,
      processId: 'pid-manual',
      relatedEventIds: [],
      componentState: newEventState,
    };

    const existingIds = activeBundle.events.map((ev) => ev.id);
    const err = validateEventInput(candidate, existingIds, editingEventId ?? undefined);
    if (err) {
      setFormError(err);
      return;
    }

    const normalized: TraceEvent = {
      ...candidate,
      timestamp: new Date(Date.parse(candidate.timestamp)).toISOString(),
    };

    setFormError(null);
    setScenarios((prev) =>
      prev.map((s) => {
        if (s.investigation.id !== activeBundle.investigation.id) return s;
        if (editingEventId) {
          return {
            ...s,
            events: s.events.map((ev) => (ev.id === editingEventId ? normalized : ev)),
            dependencies:
              editingEventId !== normalized.id
                ? s.dependencies.map((d) => ({
                    ...d,
                    sourceEventId: d.sourceEventId === editingEventId ? normalized.id : d.sourceEventId,
                    targetEventId: d.targetEventId === editingEventId ? normalized.id : d.targetEventId,
                  }))
                : s.dependencies,
          };
        }
        return { ...s, events: [...s.events, normalized] };
      })
    );

    setEditingEventId(null);
    setNewEventId('');
    setNewEventName('');
    setNewEventComp('');
  };

  const startEditEvent = (ev: TraceEvent) => {
    setEditingEventId(ev.id);
    setNewEventId(ev.id);
    setNewEventName(ev.name);
    setNewEventComp(ev.sourceComponent);
    setNewEventType(ev.eventType);
    setNewEventSeverity(ev.severity);
    setNewEventState(ev.componentState);
    setNewEventTime(ev.timestamp);
    setFormError(null);
  };

  const handleAddDependencyEdge = () => {
    if (!activeBundle) return;
    const validIds = activeBundle.events.map((e) => e.id);
    const src = newDepSource || sortedEvents[0]?.id || '';
    const tgt = newDepTarget || sortedEvents[1]?.id || '';
    const err = validateDependencyInput({ sourceEventId: src, targetEventId: tgt }, validIds);
    if (err) {
      setFormError(err);
      return;
    }

    const labelMap: Record<DependencyType, string> = {
      PRECEDES: 'Precedes',
      TRIGGERS: 'Triggers',
      REQUIRES: 'Requires',
      BLOCKS: 'Blocks',
      INFERRED_CORRELATION: 'Inferred Correlation',
    };

    const nextDep = {
      id: `DEP-U${String(activeBundle.dependencies.length + 1).padStart(2, '0')}`,
      investigationId: activeBundle.investigation.id,
      sourceEventId: src,
      targetEventId: tgt,
      dependencyType: newDepType,
      confirmed: newDepConfirmed,
      weight: newDepConfirmed ? 0.95 : 0.65,
      label: labelMap[newDepType],
      notes: newDepConfirmed ? 'Confirmed link' : 'Inferred hypothesis link',
    };

    setFormError(null);
    setScenarios((prev) =>
      prev.map((s) =>
        s.investigation.id === activeBundle.investigation.id
          ? { ...s, dependencies: [...s.dependencies, nextDep] }
          : s
      )
    );
  };

  const handleExportJson = () => {
    if (!activeBundle) return;
    const blob = new Blob([JSON.stringify(activeBundle, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${activeBundle.investigation.id.toLowerCase()}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleExportCsv = () => {
    if (!activeBundle) return;
    const header = 'id,name,event_type,description,timestamp,source_component,severity,component_state';
    const rows = sortedEvents.map((ev) =>
      [ev.id, ev.name, ev.eventType, ev.description, ev.timestamp, ev.sourceComponent, ev.severity, ev.componentState]
        .map((val) => `"${String(val).replace(/"/g, '""')}"`)
        .join(',')
    );
    const blob = new Blob([[header, ...rows].join('\n')], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${activeBundle.investigation.id.toLowerCase()}_events.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleRunAlgo = (mode: 'dfs' | 'bfs' | 'shortest' | 'cycles') => {
    const start = algoStartId && graphAnalysis.outgoing[algoStartId] ? algoStartId : sortedEvents[0]?.id;
    const end =
      algoEndId && graphAnalysis.outgoing[algoEndId]
        ? algoEndId
        : sortedEvents[sortedEvents.length - 1]?.id;
    if (!start) return;

    if (mode === 'dfs') {
      const order = runDfs(graphAnalysis.outgoing, start);
      setHighlightedPath(order);
      setAlgoOutput(`DFS traversal from ${start}: ${order.join(' -> ')}`);
    } else if (mode === 'bfs') {
      const order = runBfs(graphAnalysis.outgoing, start);
      setHighlightedPath(order);
      setAlgoOutput(`BFS traversal from ${start}: ${order.join(' -> ')}`);
    } else if (mode === 'shortest' && end) {
      const path = findShortestPath(graphAnalysis.outgoing, start, end);
      setHighlightedPath(path);
      setAlgoOutput(
        path.length > 0
          ? `Shortest BFS path (${start} to ${end}): ${path.join(' -> ')}`
          : `No directed path exists from ${start} to ${end}.`
      );
    } else if (mode === 'cycles') {
      if (graphAnalysis.cycles.length === 0) {
        setHighlightedPath(graphAnalysis.topoOrder);
        setAlgoOutput(`No cycles detected. ${graphAnalysis.topoExplanation}`);
      } else {
        const flat = graphAnalysis.cycles[0];
        setHighlightedPath(flat);
        setAlgoOutput(`Cycle detected: ${flat.join(' -> ')}. ${graphAnalysis.topoExplanation}`);
      }
    }
  };

  const updateDraft = (updater: (d: CounterfactualDraft) => CounterfactualDraft) => {
    if (!activeBundle) return;
    setDraftsByScenario((prev) => ({
      ...prev,
      [activeBundle.investigation.id]: updater(activeDraft),
    }));
    setReplayIndex(0);
    setCfSavedMessage(null);
  };

  const handleSaveSimulation = () => {
    if (!activeBundle) return;
    const rec: SavedExperimentRun = {
      id: `SIM-${String(savedRuns.length + 1).padStart(3, '0')}`,
      investigationId: activeBundle.investigation.id,
      investigationTitle: activeBundle.investigation.title,
      name: cfRunName.trim() || `Counterfactual Experiment #${savedRuns.length + 1}`,
      hypothesisNote: `Counterfactual run on ${activeBundle.investigation.category} scenario`,
      timestamp: new Date().toISOString(),
      originalOutcomeSummary: comparison.originalOutcomeSummary,
      modifiedOutcomeSummary: comparison.modifiedOutcomeSummary,
      changes: comparison.changes.map((c) => ({ ...c })),
      draftSnapshot: {
        events: activeDraft.events.map((e) => ({ ...e, relatedEventIds: [...e.relatedEventIds] })),
        dependencies: activeDraft.dependencies.map((d) => ({ ...d })),
        changes: activeDraft.changes.map((c) => ({ ...c })),
      },
      resolvedCount: comparison.resolvedFindings.length,
      newCount: comparison.newFindings.length,
      originalFindingTitles: comparison.originalFindings.map((f) => `${f.ruleCode}: ${f.title}`),
      modifiedFindingTitles: comparison.modifiedFindings.map((f) => `${f.ruleCode}: ${f.title}`),
    };
    setSavedRuns((prev) => [rec, ...prev]);
    setCfSavedMessage(`Saved experiment "${rec.name}" (${rec.id}) to Experiment History.`);
  };

  const handleReopenRun = (run: SavedExperimentRun) => {
    const exists = scenarios.some((s) => s.investigation.id === run.investigationId);
    if (!exists) return;
    setActiveScenarioId(run.investigationId);
    setDraftsByScenario((prev) => ({
      ...prev,
      [run.investigationId]: {
        events: run.draftSnapshot.events.map((e) => ({ ...e, relatedEventIds: [...e.relatedEventIds] })),
        dependencies: run.draftSnapshot.dependencies.map((d) => ({ ...d })),
        changes: run.draftSnapshot.changes.map((c) => ({ ...c })),
      },
    }));
    setReplayIndex(0);
    setActiveNav('counterfactual');
    setCfSavedMessage(`Loaded snapshot from "${run.name}" into Counterfactual Lab.`);
  };

  const handleConfirmAction = () => {
    if (!confirmState) return;
    if (confirmState.type === 'delete-investigation') {
      const targetId = confirmState.scenario.investigation.id;
      const remaining = scenarios.filter((s) => s.investigation.id !== targetId);
      setScenarios(remaining);
      setSavedRuns((prev) => prev.filter((r) => r.investigationId !== targetId));
      if (activeScenarioId === targetId) {
        setActiveScenarioId(remaining[0]?.investigation.id ?? '');
      }
      setLaunchNotice(`Deleted investigation "${confirmState.scenario.investigation.title}".`);
    } else if (confirmState.type === 'delete-event' && activeBundle) {
      const evId = confirmState.event.id;
      setScenarios((prev) =>
        prev.map((s) =>
          s.investigation.id === activeBundle.investigation.id
            ? {
                ...s,
                events: s.events.filter((e) => e.id !== evId),
                dependencies: s.dependencies.filter((d) => d.sourceEventId !== evId && d.targetEventId !== evId),
              }
            : s
        )
      );
      if (selectedEvent?.id === evId) setSelectedEvent(null);
    } else if (confirmState.type === 'delete-experiment') {
      setSavedRuns((prev) => prev.filter((r) => r.id !== confirmState.run.id));
    }
    setConfirmState(null);
  };

  const severityCounts = useMemo(() => {
    const map: Record<Severity, number> = { INFO: 0, LOW: 0, MEDIUM: 0, HIGH: 0, CRITICAL: 0 };
    for (const e of sortedEvents) map[e.severity] += 1;
    return map;
  }, [sortedEvents]);

  const maxSevCount = Math.max(1, ...Object.values(severityCounts));
  const selectedCfEvent =
    cfEventId && activeDraft.events.some((e) => e.id === cfEventId)
      ? cfEventId
      : activeDraft.events[0]?.id ?? '';
  const selectedCfDep =
    cfDepId && activeDraft.dependencies.some((d) => d.id === cfDepId)
      ? cfDepId
      : activeDraft.dependencies[0]?.id ?? '';
  const uniqueComponents = useMemo(
    () => Array.from(new Set(activeDraft.events.map((e) => e.sourceComponent))),
    [activeDraft.events]
  );
  const selectedCfComp =
    cfComponent && uniqueComponents.includes(cfComponent) ? cfComponent : uniqueComponents[0] ?? '';

  return (
    <div className="min-h-screen bg-[#0B1120] text-slate-100 flex flex-col">
      {/* Top Bar */}
      <header className="h-14 border-b border-slate-800 bg-[#0F172A] px-6 flex items-center justify-between gap-4 shrink-0">
        <div className="flex items-center gap-3 min-w-0">
          <span className="font-display text-lg font-bold tracking-tight text-slate-100 whitespace-nowrap shrink-0">
            CausalTrace
          </span>
        </div>

        <div className="hidden md:flex items-center gap-3 min-w-0">
          <label htmlFor="scenario-select" className="text-xs text-slate-400 whitespace-nowrap shrink-0">
            Active Case
          </label>
          <select
            id="scenario-select"
            value={activeBundle?.investigation.id ?? ''}
            onChange={(e) => handleScenarioSwitch(e.target.value)}
            className="rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100 focus:border-cyan-500 focus:outline-none max-w-xs truncate"
          >
            {scenarios.map((s) => (
              <option key={s.investigation.id} value={s.investigation.id}>
                {s.investigation.title} ({s.investigation.category})
              </option>
            ))}
          </select>
        </div>

        <div className="flex items-center gap-2.5 shrink-0">
          <button
            type="button"
            onClick={() => {
              setEditingScenario(null);
              setCreatorOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-cyan-600 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-cyan-500 transition-colors whitespace-nowrap shrink-0"
          >
            <Plus className="h-3.5 w-3.5" />
            Create New Investigation
          </button>
          <button
            type="button"
            onClick={() => setActiveNav('java-source')}
            className="hidden sm:inline-flex rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-700 transition-colors whitespace-nowrap shrink-0"
          >
            Browse Java Source
          </button>
        </div>
      </header>

      <div className="flex flex-1 min-h-0 flex-col lg:flex-row">
        {/* Left Sidebar */}
        <aside className="w-full lg:w-64 shrink-0 border-b lg:border-b-0 lg:border-r border-slate-800 bg-[#0F172A] p-4 flex flex-col gap-5">
          <p className="text-xs leading-relaxed text-slate-400">
            Don&apos;t Just See What Failed. Reconstruct Why It Failed.
          </p>

          <nav aria-label="Primary Workspace Navigation" className="flex flex-wrap lg:flex-col gap-1">
            {NAV_ITEMS.map((item) => {
              const Icon = item.icon;
              const isActive = activeNav === item.key;
              return (
                <button
                  key={item.key}
                  type="button"
                  onClick={() => setActiveNav(item.key)}
                  className={`flex items-center justify-between gap-2 rounded-lg px-3 py-2 text-xs font-medium transition-colors whitespace-nowrap ${
                    isActive
                      ? 'bg-blue-600/20 text-cyan-300 border border-blue-500/40'
                      : 'text-slate-300 hover:bg-slate-800/70 hover:text-white border border-transparent'
                  }`}
                >
                  <span className="flex items-center gap-2.5">
                    <Icon className="h-4 w-4 shrink-0" />
                    <span>{item.label}</span>
                  </span>
                  {item.key === 'history' && savedRuns.length > 0 && (
                    <span className="font-mono text-[11px] text-cyan-300 tabular-nums">{savedRuns.length}</span>
                  )}
                </button>
              );
            })}
          </nav>

          <div className="mt-auto hidden lg:block rounded-xl border border-slate-800 bg-[#111827] p-3.5 text-xs text-slate-400 space-y-1.5">
            <div className="font-medium text-slate-200">Desktop Target Stack</div>
            <div>Java 17 · Swing Graphics2D</div>
            <div>SQLite JDBC (7 Tables + Meta)</div>
            <div>Maven + JUnit 5</div>
          </div>
        </aside>

        {/* Main Content */}
        <main className="flex-1 overflow-y-auto p-6 lg:p-8">
          <div className="mx-auto max-w-6xl space-y-6">
            {launchNotice && (
              <div
                role="status"
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-cyan-500/40 bg-cyan-950/30 px-4 py-3 text-xs text-cyan-100"
              >
                <span>{launchNotice}</span>
                <button
                  type="button"
                  onClick={() => setLaunchNotice(null)}
                  className="text-cyan-300 hover:underline shrink-0"
                >
                  Dismiss
                </button>
              </div>
            )}

            {!activeBundle && (
              <div className="rounded-xl border border-slate-800 bg-[#111827] p-8 text-center space-y-3">
                <div className="text-sm font-medium text-slate-200">No active investigation selected</div>
                <div className="flex justify-center gap-3">
                  <button
                    type="button"
                    onClick={() => {
                      setEditingScenario(null);
                      setCreatorOpen(true);
                    }}
                    className="rounded-lg bg-cyan-600 px-4 py-2 text-xs font-medium text-white hover:bg-cyan-500"
                  >
                    Create New Investigation
                  </button>
                  <button
                    type="button"
                    onClick={handleRestoreDefaults}
                    className="rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-xs text-slate-200 hover:bg-slate-700"
                  >
                    Restore Default Scenarios
                  </button>
                </div>
              </div>
            )}

            {activeBundle && activeNav === 'overview' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div>
                    <h1 className="text-2xl font-semibold text-slate-100">
                      {activeBundle.investigation.title}
                    </h1>
                    <p className="mt-1 text-sm text-slate-400 max-w-3xl">
                      {activeBundle.investigation.description}
                    </p>
                    <p className="mt-2 text-xs text-slate-400 font-mono">
                      {activeBundle.investigation.id} · Domain: {activeBundle.investigation.category} · Status:{' '}
                      {activeBundle.investigation.status}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setEditingScenario(activeBundle);
                        setCreatorOpen(true);
                      }}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3.5 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                    >
                      Edit Scenario
                    </button>
                    <button
                      type="button"
                      onClick={() => setActiveNav('counterfactual')}
                      className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-medium text-white hover:bg-blue-500 transition-colors whitespace-nowrap shrink-0"
                    >
                      Open Counterfactual Lab
                    </button>
                  </div>
                </div>

                {unresolvedFindings.length > 0 && (
                  <div className="rounded-xl border border-amber-500/40 bg-amber-950/25 p-4 flex items-start gap-3 text-xs text-amber-100">
                    <AlertCircle className="h-4 w-4 text-amber-400 shrink-0 mt-0.5" />
                    <div className="space-y-1">
                      <div className="font-semibold text-amber-300">
                        Unresolved / Uncertain Transaction Evidence Detected
                      </div>
                      <p className="text-amber-100/90 leading-relaxed">
                        {unresolvedFindings[0].reasonForFlagging} CausalTrace keeps this outcome marked{' '}
                        <span className="font-mono font-semibold">PENDING / UNRESOLVED</span> until external confirmation evidence is provided.
                      </p>
                    </div>
                  </div>
                )}

                {/* Live Computed KPI Grid */}
                <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
                    <div className="text-xs text-slate-400">Scenario Events</div>
                    <div className="mt-2 font-mono text-2xl font-semibold text-cyan-400 tabular-nums">
                      {sortedEvents.length}
                    </div>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
                    <div className="text-xs text-slate-400">Dependencies</div>
                    <div className="mt-2 font-mono text-2xl font-semibold text-blue-400 tabular-nums">
                      {activeBundle.dependencies.length}
                    </div>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
                    <div className="text-xs text-slate-400">Graph Cycles</div>
                    <div className="mt-2 font-mono text-2xl font-semibold text-violet-400 tabular-nums">
                      {graphAnalysis.cycles.length}
                    </div>
                  </div>
                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
                    <div className="text-xs text-slate-400">Rule-Based Hypotheses</div>
                    <div className="mt-2 font-mono text-2xl font-semibold text-amber-400 tabular-nums">
                      {findings.length}
                    </div>
                  </div>
                </div>

                {/* Severity + Flagged Components */}
                <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
                  <div className="lg:col-span-7 rounded-xl border border-slate-800 bg-[#111827] p-5">
                    <div className="flex items-center justify-between mb-4">
                      <h2 className="text-sm font-semibold text-slate-100">Event Severity Distribution</h2>
                      <Activity className="h-4 w-4 text-cyan-400" />
                    </div>
                    <div className="space-y-3">
                      {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW', 'INFO'] as Severity[]).map((sev) => {
                        const count = severityCounts[sev];
                        const pct = Math.round((count / maxSevCount) * 100);
                        const barColor =
                          sev === 'CRITICAL'
                            ? 'bg-red-500'
                            : sev === 'HIGH'
                            ? 'bg-amber-500'
                            : sev === 'MEDIUM'
                            ? 'bg-violet-500'
                            : sev === 'LOW'
                            ? 'bg-blue-500'
                            : 'bg-cyan-500';
                        return (
                          <div key={sev} className="space-y-1">
                            <div className="flex justify-between text-xs">
                              <span className="text-slate-300">{sev}</span>
                              <span className="font-mono text-slate-400 tabular-nums">{count}</span>
                            </div>
                            <div className="h-2 rounded-full bg-slate-800 overflow-hidden">
                              <div className={`h-full rounded-full ${barColor}`} style={{ width: `${pct}%` }} />
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  <div className="lg:col-span-5 rounded-xl border border-slate-800 bg-[#111827] p-5 space-y-3">
                    <h2 className="text-sm font-semibold text-slate-100">
                      Non-Nominal &amp; Flagged Components
                    </h2>
                    {nonNominalEvents.length === 0 ? (
                      <p className="text-xs text-emerald-300">All scenario components currently report NOMINAL state.</p>
                    ) : (
                      <ul className="space-y-2 text-xs">
                        {nonNominalEvents.map((ev) => (
                          <li
                            key={ev.id}
                            className="rounded-lg border border-slate-800 bg-[#0B1120] px-3 py-2 space-y-0.5"
                          >
                            <div className="font-mono text-slate-200">
                              {ev.sourceComponent} · State: {ev.componentState}
                            </div>
                            <div className="text-slate-400">
                              {ev.id} — {ev.name}
                            </div>
                          </li>
                        ))}
                      </ul>
                    )}
                    <div className="pt-2 flex flex-wrap gap-2">
                      <button
                        type="button"
                        onClick={() => setActiveNav('timeline-tree')}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                      >
                        Inspect Timeline &amp; Causal Tree
                      </button>
                      <button
                        type="button"
                        onClick={() => setActiveNav('graph-rca')}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                      >
                        Run Graph Algorithms
                      </button>
                    </div>
                  </div>
                </div>

                {/* Top Findings Table */}
                <div className="rounded-xl border border-slate-800 bg-[#111827] p-5">
                  <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                    <h2 className="text-sm font-semibold text-slate-100">
                      Active Root Cause Hypotheses ({findings.length})
                    </h2>
                    <span className="text-xs text-slate-400">
                      Rule-based heuristic scores — temporal order never proves causation
                    </span>
                  </div>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-slate-800 text-slate-400">
                        <tr>
                          <th className="py-2 pr-4">Rule</th>
                          <th className="py-2 pr-4">Hypothesis</th>
                          <th className="py-2 pr-4">Evidence</th>
                          <th className="py-2 text-right">Rule Score</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800/70">
                        {findings.map((f) => (
                          <tr key={f.id} className="hover:bg-slate-800/40">
                            <td className="py-2.5 pr-4 font-mono text-cyan-300 whitespace-nowrap">{f.ruleCode}</td>
                            <td className="py-2.5 pr-4 text-slate-100">{f.title}</td>
                            <td className="py-2.5 pr-4 text-slate-400">{f.evidenceUsed}</td>
                            <td className="py-2.5 text-right font-mono text-slate-200 tabular-nums">
                              {Math.round(f.confidenceScore * 100)}%
                            </td>
                          </tr>
                        ))}
                        {findings.length === 0 && (
                          <tr>
                            <td colSpan={4} className="py-4 text-center text-slate-400">
                              No failure or anomaly hypotheses triggered for this scenario.
                            </td>
                          </tr>
                        )}
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            )}

            {activeNav === 'investigations' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <h1 className="text-xl font-semibold text-slate-100">Investigations Library</h1>
                    <p className="text-sm text-slate-400">
                      Manage default domain scenarios or create, edit, launch, and remove custom investigations
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={handleRestoreDefaults}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-2 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                      Restore Default Scenarios
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setEditingScenario(null);
                        setCreatorOpen(true);
                      }}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-cyan-600 px-4 py-2 text-xs font-medium text-white hover:bg-cyan-500"
                    >
                      <Plus className="h-3.5 w-3.5" />
                      New Investigation
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-1 gap-4">
                  {scenarios.map((bundle) => {
                    const isActive = bundle.investigation.id === activeBundle?.investigation.id;
                    return (
                      <div
                        key={bundle.investigation.id}
                        className={`rounded-xl border p-5 space-y-3 transition-colors ${
                          isActive
                            ? 'border-cyan-500/50 bg-[#111827]'
                            : 'border-slate-800 bg-[#111827] hover:border-slate-700'
                        }`}
                      >
                        <div className="flex flex-wrap items-start justify-between gap-4">
                          <div className="space-y-1 max-w-2xl">
                            <div className="flex items-center gap-2">
                              <h2 className="text-base font-semibold text-slate-100">
                                {bundle.investigation.title}
                              </h2>
                              {isActive && (
                                <span className="font-mono text-[11px] text-cyan-400">· Active</span>
                              )}
                            </div>
                            <p className="text-xs leading-relaxed text-slate-300">
                              {bundle.investigation.description}
                            </p>
                            <div className="font-mono text-[11px] text-slate-400">
                              {bundle.investigation.id} · Domain: {bundle.investigation.category} ·{' '}
                              {bundle.events.length} events · {bundle.dependencies.length} dependencies · Status:{' '}
                              {bundle.investigation.status}
                            </div>
                          </div>

                          <div className="flex flex-wrap items-center gap-2 shrink-0">
                            <button
                              type="button"
                              onClick={() => handleLaunchInvestigation(bundle, 'overview')}
                              className="rounded-lg bg-blue-600 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-blue-500"
                            >
                              Launch Investigation
                            </button>
                            <button
                              type="button"
                              onClick={() => {
                                setEditingScenario(bundle);
                                setCreatorOpen(true);
                              }}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                            >
                              <Pencil className="h-3 w-3" />
                              Edit
                            </button>
                            <button
                              type="button"
                              aria-label={`Delete investigation ${bundle.investigation.title}`}
                              onClick={() => setConfirmState({ type: 'delete-investigation', scenario: bundle })}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-red-400 hover:text-red-300"
                            >
                              <Trash2 className="h-3 w-3" />
                              Delete
                            </button>
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {activeBundle && activeNav === 'events' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <h1 className="text-xl font-semibold text-slate-100">Event Explorer &amp; Dependencies</h1>
                    <p className="text-sm text-slate-400">
                      Filter, edit, export, or add validated events and dependency links to {activeBundle.investigation.id}
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <input
                      type="text"
                      aria-label="Search events"
                      value={searchQuery}
                      onChange={(e) => setSearchQuery(e.target.value)}
                      placeholder="Search ID, name, component..."
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-3 py-1.5 text-xs text-slate-100 placeholder:text-slate-500 focus:border-cyan-500 focus:outline-none"
                    />
                    <select
                      aria-label="Filter by severity"
                      value={severityFilter}
                      onChange={(e) => setSeverityFilter(e.target.value)}
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-3 py-1.5 text-xs text-slate-100 focus:border-cyan-500 focus:outline-none"
                    >
                      <option value="ALL">All Severities</option>
                      <option value="CRITICAL">CRITICAL</option>
                      <option value="HIGH">HIGH</option>
                      <option value="MEDIUM">MEDIUM</option>
                      <option value="LOW">LOW</option>
                      <option value="INFO">INFO</option>
                    </select>
                    <select
                      aria-label="Filter by status"
                      value={stateFilter}
                      onChange={(e) => setStateFilter(e.target.value)}
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-3 py-1.5 text-xs text-slate-100 focus:border-cyan-500 focus:outline-none"
                    >
                      <option value="ALL">All Statuses</option>
                      <option value="NOMINAL">NOMINAL</option>
                      <option value="DEGRADED">DEGRADED</option>
                      <option value="FAILED">FAILED</option>
                      <option value="PENDING">PENDING</option>
                    </select>
                    <button
                      type="button"
                      onClick={handleExportCsv}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      <Download className="h-3.5 w-3.5" />
                      CSV
                    </button>
                    <button
                      type="button"
                      onClick={handleExportJson}
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      <Download className="h-3.5 w-3.5" />
                      JSON
                    </button>
                  </div>
                </div>

                <div className="rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="border-b border-slate-800 bg-[#0F172A] text-slate-400">
                        <tr>
                          <th className="px-4 py-2.5">ID</th>
                          <th className="px-4 py-2.5">Timestamp (UTC)</th>
                          <th className="px-4 py-2.5">Name</th>
                          <th className="px-4 py-2.5">Type</th>
                          <th className="px-4 py-2.5">Component</th>
                          <th className="px-4 py-2.5">Severity</th>
                          <th className="px-4 py-2.5">Status</th>
                          <th className="px-4 py-2.5 text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-800/70">
                        {filteredEvents.map((ev) => (
                          <tr key={ev.id} className="hover:bg-slate-800/40">
                            <td className="px-4 py-2.5 font-mono text-cyan-300 whitespace-nowrap">{ev.id}</td>
                            <td className="px-4 py-2.5 font-mono text-slate-400 tabular-nums whitespace-nowrap">
                              {ev.timestamp}
                            </td>
                            <td className="px-4 py-2.5 text-slate-100">{ev.name}</td>
                            <td className="px-4 py-2.5 font-mono text-slate-300">{ev.eventType}</td>
                            <td className="px-4 py-2.5 font-mono text-slate-300">{ev.sourceComponent}</td>
                            <td className="px-4 py-2.5 font-mono text-slate-200">{ev.severity}</td>
                            <td className="px-4 py-2.5 font-mono text-slate-300">{ev.componentState}</td>
                            <td className="px-4 py-2.5 text-right whitespace-nowrap space-x-2">
                              <button
                                type="button"
                                onClick={() => startEditEvent(ev)}
                                className="text-cyan-300 hover:underline"
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                aria-label={`Delete event ${ev.id}`}
                                onClick={() => setConfirmState({ type: 'delete-event', event: ev })}
                                className="text-red-400 hover:text-red-300"
                              >
                                Delete
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>

                {/* Add / Edit Event + Link Dependency */}
                <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
                  <form
                    onSubmit={handleAddOrUpdateEvent}
                    className="lg:col-span-7 rounded-xl border border-slate-800 bg-[#111827] p-5 space-y-4"
                  >
                    <div className="flex items-center justify-between">
                      <h2 className="text-sm font-semibold text-slate-100">
                        {editingEventId ? `Edit Event (${editingEventId})` : 'Add Manual Event'}
                      </h2>
                      {editingEventId && (
                        <button
                          type="button"
                          onClick={() => {
                            setEditingEventId(null);
                            setNewEventId('');
                            setNewEventName('');
                            setNewEventComp('');
                          }}
                          className="text-xs text-slate-400 hover:text-slate-200"
                        >
                          Cancel Edit
                        </button>
                      )}
                    </div>
                    {formError && (
                      <div
                        role="alert"
                        className="rounded-lg border border-red-500/40 bg-red-950/40 px-3 py-2 text-xs text-red-300"
                      >
                        {formError}
                      </div>
                    )}
                    <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                      <div>
                        <label htmlFor="ev-id" className="block text-xs text-slate-400 mb-1">
                          Event ID (unique)
                        </label>
                        <input
                          id="ev-id"
                          type="text"
                          value={newEventId}
                          onChange={(e) => setNewEventId(e.target.value)}
                          placeholder={`EVT-U${String(sortedEvents.length + 1).padStart(2, '0')}`}
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 font-mono text-xs text-slate-100"
                        />
                      </div>
                      <div className="sm:col-span-2">
                        <label htmlFor="ev-name" className="block text-xs text-slate-400 mb-1">
                          Event Name *
                        </label>
                        <input
                          id="ev-name"
                          type="text"
                          value={newEventName}
                          onChange={(e) => setNewEventName(e.target.value)}
                          placeholder="e.g. Payment Gateway Timeout"
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100"
                        />
                      </div>
                      <div>
                        <label htmlFor="ev-comp" className="block text-xs text-slate-400 mb-1">
                          Component *
                        </label>
                        <input
                          id="ev-comp"
                          type="text"
                          value={newEventComp}
                          onChange={(e) => setNewEventComp(e.target.value)}
                          placeholder="e.g. Payment Service"
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100"
                        />
                      </div>
                      <div>
                        <label htmlFor="ev-type" className="block text-xs text-slate-400 mb-1">
                          Type
                        </label>
                        <select
                          id="ev-type"
                          value={newEventType}
                          onChange={(e) => setNewEventType(e.target.value as EventType)}
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100"
                        >
                          <option value="ERROR">ERROR</option>
                          <option value="TIMEOUT">TIMEOUT</option>
                          <option value="RESOURCE_LOCK">RESOURCE_LOCK</option>
                          <option value="DEPENDENCY_CHECK">DEPENDENCY_CHECK</option>
                          <option value="STATE_CHANGE">STATE_CHANGE</option>
                          <option value="HEARTBEAT">HEARTBEAT</option>
                          <option value="SERVICE_START">SERVICE_START</option>
                        </select>
                      </div>
                      <div>
                        <label htmlFor="ev-sev" className="block text-xs text-slate-400 mb-1">
                          Severity
                        </label>
                        <select
                          id="ev-sev"
                          value={newEventSeverity}
                          onChange={(e) => setNewEventSeverity(e.target.value as Severity)}
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100"
                        >
                          <option value="INFO">INFO</option>
                          <option value="LOW">LOW</option>
                          <option value="MEDIUM">MEDIUM</option>
                          <option value="HIGH">HIGH</option>
                          <option value="CRITICAL">CRITICAL</option>
                        </select>
                      </div>
                      <div>
                        <label htmlFor="ev-state" className="block text-xs text-slate-400 mb-1">
                          Status
                        </label>
                        <select
                          id="ev-state"
                          value={newEventState}
                          onChange={(e) => setNewEventState(e.target.value as ComponentState)}
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 text-xs text-slate-100"
                        >
                          <option value="NOMINAL">NOMINAL</option>
                          <option value="DEGRADED">DEGRADED</option>
                          <option value="FAILED">FAILED</option>
                          <option value="PENDING">PENDING</option>
                        </select>
                      </div>
                      <div className="sm:col-span-2">
                        <label htmlFor="ev-time" className="block text-xs text-slate-400 mb-1">
                          UTC Timestamp *
                        </label>
                        <input
                          id="ev-time"
                          type="text"
                          value={newEventTime}
                          onChange={(e) => setNewEventTime(e.target.value)}
                          className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-1.5 font-mono text-xs text-slate-100"
                        />
                      </div>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <button
                        type="submit"
                        className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-medium text-white hover:bg-blue-500 transition-colors"
                      >
                        {editingEventId ? 'Save Event Changes' : 'Add Event to Investigation'}
                      </button>
                      <button
                        type="button"
                        onClick={() => handleLaunchInvestigation(activeBundle, 'graph-rca')}
                        className="rounded-lg border border-cyan-500/40 bg-cyan-950/30 px-4 py-2 text-xs font-medium text-cyan-200 hover:bg-cyan-900/40"
                      >
                        Launch Investigation
                      </button>
                    </div>
                  </form>

                  <div className="lg:col-span-5 rounded-xl border border-slate-800 bg-[#111827] p-5 space-y-3">
                    <h2 className="text-sm font-semibold text-slate-100">
                      Link Dependency ({activeBundle.dependencies.length})
                    </h2>
                    <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                      <select
                        aria-label="Dependency source event"
                        value={newDepSource || sortedEvents[0]?.id || ''}
                        onChange={(e) => setNewDepSource(e.target.value)}
                        className="rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                      >
                        {sortedEvents.map((ev) => (
                          <option key={ev.id} value={ev.id}>
                            From: {ev.id}
                          </option>
                        ))}
                      </select>
                      <select
                        aria-label="Dependency target event"
                        value={newDepTarget || sortedEvents[1]?.id || ''}
                        onChange={(e) => setNewDepTarget(e.target.value)}
                        className="rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                      >
                        {sortedEvents.map((ev) => (
                          <option key={ev.id} value={ev.id}>
                            To: {ev.id}
                          </option>
                        ))}
                      </select>
                      <select
                        aria-label="Dependency relationship type"
                        value={newDepType}
                        onChange={(e) => setNewDepType(e.target.value as DependencyType)}
                        className="rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                      >
                        <option value="PRECEDES">PRECEDES</option>
                        <option value="TRIGGERS">TRIGGERS</option>
                        <option value="REQUIRES">REQUIRES</option>
                        <option value="BLOCKS">BLOCKS</option>
                        <option value="INFERRED_CORRELATION">INFERRED_CORRELATION</option>
                      </select>
                      <label className="flex items-center gap-2 text-xs text-slate-300">
                        <input
                          type="checkbox"
                          checked={newDepConfirmed}
                          onChange={(e) => setNewDepConfirmed(e.target.checked)}
                          className="rounded border-slate-600 bg-[#0B1120]"
                        />
                        Confirmed
                      </label>
                    </div>
                    <button
                      type="button"
                      onClick={handleAddDependencyEdge}
                      disabled={sortedEvents.length < 2}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 disabled:opacity-40"
                    >
                      Add Dependency Edge
                    </button>

                    <div className="max-h-40 overflow-y-auto space-y-1 text-xs pt-1">
                      {activeBundle.dependencies.map((d) => (
                        <div
                          key={d.id}
                          className="flex items-center justify-between rounded border border-slate-800 bg-[#0B1120] px-2.5 py-1"
                        >
                          <span className="font-mono text-slate-300">
                            {d.sourceEventId} -&gt; {d.targetEventId} ({d.label})
                          </span>
                          <button
                            type="button"
                            aria-label={`Remove dependency ${d.id}`}
                            onClick={() =>
                              setScenarios((prev) =>
                                prev.map((s) =>
                                  s.investigation.id === activeBundle.investigation.id
                                    ? { ...s, dependencies: s.dependencies.filter((item) => item.id !== d.id) }
                                    : s
                                )
                              )
                            }
                            className="text-red-400 hover:text-red-300"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            )}

            {activeBundle && activeNav === 'timeline-tree' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <h1 className="text-xl font-semibold text-slate-100">
                      Interactive Timeline &amp; Causal Tree
                    </h1>
                    <p className="text-sm text-slate-400">
                      Click any timeline marker or tree node to inspect event telemetry and provenance
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <label htmlFor="focal-select" className="text-xs text-slate-400">
                      Focal Outcome:
                    </label>
                    <select
                      id="focal-select"
                      value={resolvedFocalId}
                      onChange={(e) => setFocalEventId(e.target.value)}
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-3 py-1.5 font-mono text-xs text-slate-100"
                    >
                      {sortedEvents.map((ev) => (
                        <option key={ev.id} value={ev.id}>
                          {ev.id} · {ev.name}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <TimelineSvg
                  events={sortedEvents}
                  selectedEventId={selectedEvent?.id ?? null}
                  onSelectEvent={setSelectedEvent}
                />

                {selectedEvent && (
                  <div className="rounded-xl border border-cyan-500/40 bg-[#111827] p-4 text-xs space-y-1">
                    <div className="font-mono text-cyan-300 font-semibold">
                      {selectedEvent.id} · {selectedEvent.name}
                    </div>
                    <div className="text-slate-300">{selectedEvent.description}</div>
                    <div className="text-slate-400 font-mono tabular-nums">
                      {selectedEvent.timestamp} · {selectedEvent.sourceComponent} · {selectedEvent.eventType} ·{' '}
                      {selectedEvent.severity} · Status: {selectedEvent.componentState}
                    </div>
                  </div>
                )}

                <CausalTreeSvg
                  events={sortedEvents}
                  dependencies={activeBundle.dependencies}
                  focalEventId={resolvedFocalId}
                  selectedEventId={selectedEvent?.id ?? null}
                  onSelectEvent={setSelectedEvent}
                />
              </div>
            )}

            {activeBundle && activeNav === 'graph-rca' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <div className="flex items-center gap-2">
                      <h1 className="text-xl font-semibold text-slate-100">
                        Dependency Graph Algorithms &amp; Root Cause Hypotheses
                      </h1>
                      <button
                        type="button"
                        onClick={() => setShowGlossary((v) => !v)}
                        title="Explain graph and investigation terms"
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-700 bg-slate-800 px-2.5 py-1 text-[11px] text-cyan-300 hover:bg-slate-700"
                      >
                        <Info className="h-3.5 w-3.5" />
                        {showGlossary ? 'Hide Guide' : 'Term Guide'}
                      </button>
                    </div>
                    <p className="text-sm text-slate-400">
                      Execute DFS, BFS, Shortest Path, Cycle Detection, and Kahn Topological Sorting
                    </p>
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <select
                      aria-label="Algorithm start event"
                      value={algoStartId || sortedEvents[0]?.id || ''}
                      onChange={(e) => setAlgoStartId(e.target.value)}
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                    >
                      {sortedEvents.map((ev) => (
                        <option key={ev.id} value={ev.id}>
                          From: {ev.id}
                        </option>
                      ))}
                    </select>
                    <select
                      aria-label="Algorithm target event"
                      value={algoEndId || sortedEvents[sortedEvents.length - 1]?.id || ''}
                      onChange={(e) => setAlgoEndId(e.target.value)}
                      className="rounded-lg border border-slate-700 bg-[#0F172A] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                    >
                      {sortedEvents.map((ev) => (
                        <option key={ev.id} value={ev.id}>
                          To: {ev.id}
                        </option>
                      ))}
                    </select>
                    <button
                      type="button"
                      title="Depth-First Search explores deep dependency chains before backtracking"
                      onClick={() => handleRunAlgo('dfs')}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                    >
                      Run DFS
                    </button>
                    <button
                      type="button"
                      title="Breadth-First Search explores downstream events level by level"
                      onClick={() => handleRunAlgo('bfs')}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                    >
                      Run BFS
                    </button>
                    <button
                      type="button"
                      title="Finds the fewest dependency hops between the From and To events"
                      onClick={() => handleRunAlgo('shortest')}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                    >
                      Shortest Path
                    </button>
                    <button
                      type="button"
                      title="Checks for circular loops and computes valid execution order (Topological Sort)"
                      onClick={() => handleRunAlgo('cycles')}
                      className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500 whitespace-nowrap"
                    >
                      Detect Cycles &amp; Topo Sort
                    </button>
                  </div>
                </div>

                {showGlossary && (
                  <div className="rounded-xl border border-slate-700 bg-[#0F172A] p-4 grid grid-cols-1 gap-3 md:grid-cols-3 text-xs text-slate-300">
                    <div>
                      <span className="font-semibold text-cyan-300">DAG &amp; Topological Sort:</span> A Directed Acyclic Graph has no circular loops, allowing a clean step-by-step prerequisite order.
                    </div>
                    <div>
                      <span className="font-semibold text-cyan-300">Observed vs. Inferred:</span> Solid blue edges represent confirmed links; dashed purple edges indicate inferred correlation that requires evidence.
                    </div>
                    <div>
                      <span className="font-semibold text-cyan-300">Rule-Based Score:</span> Heuristic score showing how strongly rules match the evidence—not a guaranteed mathematical probability.
                    </div>
                  </div>
                )}

                <DependencyGraphSvg
                  events={sortedEvents}
                  dependencies={activeBundle.dependencies}
                  suspiciousEdgeIds={graphAnalysis.suspiciousEdgeIds}
                  highlightedPath={highlightedPath}
                  selectedNodeId={selectedEvent?.id ?? null}
                  onSelectNode={(id) => setSelectedEvent(sortedEvents.find((e) => e.id === id) ?? null)}
                />

                <div className="rounded-xl border border-slate-800 bg-[#0F172A] p-4 font-mono text-xs text-slate-200 space-y-1">
                  <div>
                    DAG Status: {graphAnalysis.acyclic ? 'ACYCLIC (Valid DAG)' : 'CYCLIC (Ordering Blocked)'} · Cycles:{' '}
                    {graphAnalysis.cycles.length}
                  </div>
                  <div className="text-slate-300">{algoOutput || graphAnalysis.topoExplanation}</div>
                </div>

                <div className="rounded-xl border border-slate-800 bg-[#111827] p-5 space-y-3">
                  <div>
                    <h2 className="text-sm font-semibold text-slate-100">
                      Explainable Root Cause Analysis Hypotheses
                    </h2>
                    <p className="text-xs text-slate-400">
                      Transparent rule-based findings citing exact evidence. Temporal order does not prove causation.
                    </p>
                  </div>
                  <div className="space-y-3">
                    {findings.map((f) => (
                      <div key={f.id} className="rounded-lg border border-slate-800 bg-[#0B1120] p-4 space-y-1.5">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="text-sm font-medium text-slate-100">{f.title}</span>
                          <span
                            title="Rule-based heuristic score, not guaranteed probability"
                            className="font-mono text-xs text-cyan-300 tabular-nums"
                          >
                            {f.ruleCode} · {f.priorityLevel} · Rule Score {Math.round(f.confidenceScore * 100)}%
                          </span>
                        </div>
                        <p className="text-xs text-slate-300">Evidence: {f.evidenceUsed}</p>
                        <p className="text-xs text-slate-400">Rationale: {f.reasonForFlagging}</p>
                        <p className="text-xs text-violet-300">Next step: {f.nextStep}</p>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            )}

            {activeBundle && activeNav === 'counterfactual' && (
              <div className="space-y-6">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <h1 className="text-xl font-semibold text-slate-100">Counterfactual Replay Laboratory</h1>
                    <p className="text-sm text-slate-400">
                      Perturb an isolated scenario copy without mutating the original investigation
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => setActiveNav('history')}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      Experiment History ({savedRuns.length})
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setDraftsByScenario((prev) => ({
                          ...prev,
                          [activeBundle.investigation.id]: createCounterfactualDraft(
                            activeBundle.events,
                            activeBundle.dependencies
                          ),
                        }));
                        setCfSavedMessage(null);
                      }}
                      className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700"
                    >
                      <RotateCcw className="h-3.5 w-3.5" />
                      Reset Counterfactual
                    </button>
                  </div>
                </div>

                {cfSavedMessage && (
                  <div className="flex items-center justify-between rounded-xl border border-emerald-500/40 bg-emerald-950/30 px-4 py-2.5 text-xs text-emerald-200">
                    <span>{cfSavedMessage}</span>
                    <button
                      type="button"
                      onClick={() => setActiveNav('history')}
                      className="font-medium text-emerald-300 hover:underline"
                    >
                      View in Experiment History
                    </button>
                  </div>
                )}

                {/* Perturbation Controls */}
                <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 grid grid-cols-1 gap-4 lg:grid-cols-3">
                  <div className="space-y-2">
                    <label htmlFor="cf-event" className="block text-xs font-medium text-slate-300">
                      Event Perturbation
                    </label>
                    <select
                      id="cf-event"
                      value={selectedCfEvent}
                      onChange={(e) => setCfEventId(e.target.value)}
                      className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                    >
                      {activeDraft.events.map((ev) => (
                        <option key={ev.id} value={ev.id}>
                          {ev.id} · {ev.name}
                        </option>
                      ))}
                    </select>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => updateDraft((d) => applyRemoveEvent(d, selectedCfEvent))}
                        disabled={!selectedCfEvent}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 disabled:opacity-40"
                      >
                        Remove Event
                      </button>
                      <input
                        type="number"
                        aria-label="Timestamp shift seconds"
                        value={cfShiftSec}
                        onChange={(e) => setCfShiftSec(e.target.value)}
                        className="w-20 rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                      />
                      <button
                        type="button"
                        onClick={() =>
                          updateDraft((d) =>
                            applyShiftTimestamp(d, selectedCfEvent, Number(cfShiftSec) || 0)
                          )
                        }
                        disabled={!selectedCfEvent}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 disabled:opacity-40"
                      >
                        Shift (s)
                      </button>
                    </div>
                  </div>

                  <div className="space-y-2">
                    <label htmlFor="cf-dep" className="block text-xs font-medium text-slate-300">
                      Dependency Edge Perturbation
                    </label>
                    <select
                      id="cf-dep"
                      value={selectedCfDep}
                      onChange={(e) => setCfDepId(e.target.value)}
                      className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                    >
                      {activeDraft.dependencies.map((d) => (
                        <option key={d.id} value={d.id}>
                          {d.id}: {d.sourceEventId} -&gt; {d.targetEventId} ({d.label})
                        </option>
                      ))}
                    </select>
                    <button
                      type="button"
                      onClick={() => updateDraft((d) => applyRemoveDependency(d, selectedCfDep))}
                      disabled={!selectedCfDep}
                      className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 disabled:opacity-40"
                    >
                      Break Selected Dependency
                    </button>
                  </div>

                  <div className="space-y-2">
                    <label htmlFor="cf-comp" className="block text-xs font-medium text-slate-300">
                      Component State &amp; Save Run
                    </label>
                    <div className="flex gap-2">
                      <select
                        id="cf-comp"
                        value={selectedCfComp}
                        onChange={(e) => setCfComponent(e.target.value)}
                        className="flex-1 rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100 min-w-0"
                      >
                        {uniqueComponents.map((c) => (
                          <option key={c} value={c}>
                            {c}
                          </option>
                        ))}
                      </select>
                      <select
                        aria-label="Target component state"
                        value={cfTargetState}
                        onChange={(e) => setCfTargetState(e.target.value as ComponentState)}
                        className="rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                      >
                        <option value="NOMINAL">NOMINAL</option>
                        <option value="DEGRADED">DEGRADED</option>
                        <option value="FAILED">FAILED</option>
                        <option value="PENDING">PENDING</option>
                      </select>
                      <button
                        type="button"
                        onClick={() =>
                          updateDraft((d) => applySetComponentState(d, selectedCfComp, cfTargetState))
                        }
                        disabled={!selectedCfComp}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap"
                      >
                        Apply State
                      </button>
                    </div>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        aria-label="Simulation run name"
                        value={cfRunName}
                        onChange={(e) => setCfRunName(e.target.value)}
                        className="flex-1 rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 text-xs text-slate-100"
                      />
                      <button
                        type="button"
                        onClick={handleSaveSimulation}
                        className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500 whitespace-nowrap"
                      >
                        Save Run
                      </button>
                    </div>
                  </div>
                </div>

                {/* Original vs Modified Comparison */}
                <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 space-y-2">
                    <h2 className="text-xs font-semibold text-blue-400">ORIGINAL SCENARIO</h2>
                    <div className="font-mono text-xs text-slate-200 tabular-nums">
                      {comparison.originalOutcomeSummary}
                    </div>
                    <ul className="space-y-1 text-xs text-slate-400">
                      {comparison.originalFindings.map((f) => (
                        <li key={f.id}>
                          {f.ruleCode}: {f.title}
                        </li>
                      ))}
                    </ul>
                  </div>

                  <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 space-y-2">
                    <h2 className="text-xs font-semibold text-cyan-400">MODIFIED COUNTERFACTUAL SCENARIO</h2>
                    <div className="font-mono text-xs text-slate-200 tabular-nums">
                      {comparison.modifiedOutcomeSummary}
                    </div>
                    <div className="text-xs text-emerald-400 font-mono">
                      Resolved: {comparison.resolvedFindings.length} · Newly Introduced:{' '}
                      {comparison.newFindings.length}
                    </div>
                    <ul className="space-y-1 text-xs text-slate-300">
                      {comparison.modifiedFindings.map((f) => (
                        <li key={f.id}>
                          {f.ruleCode}: {f.title}
                        </li>
                      ))}
                      {comparison.modifiedFindings.length === 0 && (
                        <li className="text-emerald-300">
                          All original failure hypotheses resolved under simulation rules.
                        </li>
                      )}
                    </ul>
                  </div>
                </div>

                {/* Replay Stepper */}
                <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-mono text-xs text-slate-200 tabular-nums">
                      Replay Step {replayIndex + 1} / {comparison.replaySteps.length}
                    </span>
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => setReplayIndex((i) => Math.max(0, i - 1))}
                        disabled={replayIndex === 0}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 disabled:opacity-40"
                      >
                        Prev Step
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          setReplayIndex((i) => Math.min(comparison.replaySteps.length - 1, i + 1))
                        }
                        disabled={replayIndex >= comparison.replaySteps.length - 1}
                        className="rounded-lg border border-slate-700 bg-slate-800 px-3 py-1 text-xs text-slate-200 disabled:opacity-40"
                      >
                        Next Step
                      </button>
                    </div>
                  </div>
                  {comparison.replaySteps[replayIndex] && (
                    <div className="rounded-lg bg-[#0B1120] border border-slate-800 p-3 text-xs">
                      <div className="font-mono text-cyan-300">
                        {comparison.replaySteps[replayIndex].status} · {comparison.replaySteps[replayIndex].phase}
                      </div>
                      <div className="mt-1 text-slate-300">
                        {comparison.replaySteps[replayIndex].description}
                      </div>
                    </div>
                  )}
                </div>
              </div>
            )}

            {activeNav === 'history' && (
              <ExperimentHistoryView
                runs={savedRuns}
                activeInvestigationId={activeBundle?.investigation.id ?? ''}
                onReopenRun={handleReopenRun}
                onRequestDeleteRun={(run) => setConfirmState({ type: 'delete-experiment', run })}
              />
            )}

            {activeNav === 'java-source' && <JavaSourceExplorer />}

            {activeNav === 'docs' && <ArchitectureDocsView />}
          </div>
        </main>
      </div>

      <CreateInvestigationModal
        open={creatorOpen}
        initialBundle={editingScenario}
        onClose={() => {
          setCreatorOpen(false);
          setEditingScenario(null);
        }}
        onSave={handleSaveModalScenario}
      />

      <ConfirmDialog
        open={confirmState !== null}
        title={
          confirmState?.type === 'delete-investigation'
            ? `Delete Investigation "${confirmState.scenario.investigation.title}"?`
            : confirmState?.type === 'delete-event'
            ? `Delete Event "${confirmState.event.id}"?`
            : confirmState?.type === 'delete-experiment'
            ? `Delete Saved Experiment "${confirmState.run.name}"?`
            : ''
        }
        message={
          confirmState?.type === 'delete-investigation'
            ? 'This will remove the scenario, its events, dependencies, and any linked experiment history from your workspace.'
            : confirmState?.type === 'delete-event'
            ? 'Removing this event will also delete any dependency edges connected to it.'
            : 'This saved counterfactual experiment snapshot will be permanently removed.'
        }
        onConfirm={handleConfirmAction}
        onCancel={() => setConfirmState(null)}
      />
    </div>
  );
}
