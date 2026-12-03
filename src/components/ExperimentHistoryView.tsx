import React, { useMemo, useState } from 'react';
import { ArrowRightLeft, RotateCcw, Trash2 } from 'lucide-react';
import { SavedExperimentRun } from '../engine/types';

interface ExperimentHistoryViewProps {
  runs: SavedExperimentRun[];
  activeInvestigationId: string;
  onReopenRun: (run: SavedExperimentRun) => void;
  onRequestDeleteRun: (run: SavedExperimentRun) => void;
}

export const ExperimentHistoryView: React.FC<ExperimentHistoryViewProps> = ({
  runs,
  activeInvestigationId,
  onReopenRun,
  onRequestDeleteRun,
}) => {
  const [filterMode, setFilterMode] = useState<'ALL' | 'ACTIVE'>('ALL');
  const [selectedRunId, setSelectedRunId] = useState<string>('');
  const [compareIds, setCompareIds] = useState<string[]>([]);

  const visibleRuns = useMemo(() => {
    if (filterMode === 'ACTIVE') {
      return runs.filter((r) => r.investigationId === activeInvestigationId);
    }
    return runs;
  }, [runs, filterMode, activeInvestigationId]);

  const activeRun = useMemo(
    () => visibleRuns.find((r) => r.id === selectedRunId) ?? visibleRuns[0] ?? null,
    [visibleRuns, selectedRunId]
  );

  const toggleCompare = (id: string) => {
    setCompareIds((prev) => {
      if (prev.includes(id)) return prev.filter((item) => item !== id);
      if (prev.length >= 2) return [prev[1], id];
      return [...prev, id];
    });
  };

  const comparedRuns = useMemo(
    () =>
      compareIds
        .map((id) => runs.find((r) => r.id === id))
        .filter((r): r is SavedExperimentRun => Boolean(r)),
    [compareIds, runs]
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold text-slate-100">Experiment History</h1>
          <p className="text-sm text-slate-400">
            Review saved counterfactual experiments, compare any two runs side-by-side, or reopen a snapshot into the lab
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setFilterMode('ALL')}
            className={`rounded-lg px-3 py-1.5 text-xs font-medium ${
              filterMode === 'ALL'
                ? 'bg-blue-600 text-white'
                : 'border border-slate-700 bg-slate-800 text-slate-300 hover:bg-slate-700'
            }`}
          >
            All Investigations ({runs.length})
          </button>
          <button
            type="button"
            onClick={() => setFilterMode('ACTIVE')}
            className={`rounded-lg px-3 py-1.5 text-xs font-medium ${
              filterMode === 'ACTIVE'
                ? 'bg-blue-600 text-white'
                : 'border border-slate-700 bg-slate-800 text-slate-300 hover:bg-slate-700'
            }`}
          >
            Current Case Only
          </button>
        </div>
      </div>

      {visibleRuns.length === 0 ? (
        <div className="rounded-xl border border-slate-800 bg-[#111827] p-8 text-center space-y-2">
          <div className="text-sm font-medium text-slate-200">No saved counterfactual experiments yet</div>
          <p className="text-xs text-slate-400">
            Open the Counterfactual Lab, apply at least one event, dependency, or component-state perturbation, and click Save Run.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Saved Run List */}
          <div className="lg:col-span-6 rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
            <div className="border-b border-slate-800 bg-[#0F172A] px-4 py-3 text-xs font-semibold text-slate-200">
              Saved Runs (Check up to 2 to compare)
            </div>
            <div className="divide-y divide-slate-800/70">
              {visibleRuns.map((run) => {
                const isSelected = activeRun?.id === run.id;
                const isChecked = compareIds.includes(run.id);
                return (
                  <div
                    key={run.id}
                    className={`p-4 space-y-2 transition-colors ${
                      isSelected ? 'bg-blue-950/30' : 'hover:bg-slate-800/40'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex items-start gap-2.5">
                        <input
                          type="checkbox"
                          aria-label={`Select ${run.name} for comparison`}
                          checked={isChecked}
                          onChange={() => toggleCompare(run.id)}
                          className="mt-0.5 rounded border-slate-600 bg-[#0B1120]"
                        />
                        <button
                          type="button"
                          onClick={() => setSelectedRunId(run.id)}
                          className="text-left"
                        >
                          <div className="text-sm font-medium text-slate-100">{run.name}</div>
                          <div className="font-mono text-[11px] text-slate-400">
                            {run.id} · {run.investigationTitle}
                          </div>
                        </button>
                      </div>

                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => onReopenRun(run)}
                          className="inline-flex items-center gap-1 rounded-lg border border-cyan-500/40 bg-cyan-950/40 px-2.5 py-1 text-[11px] text-cyan-200 hover:bg-cyan-900/50"
                        >
                          <RotateCcw className="h-3 w-3" />
                          Reopen
                        </button>
                        <button
                          type="button"
                          aria-label={`Delete experiment ${run.name}`}
                          onClick={() => onRequestDeleteRun(run)}
                          className="rounded-lg border border-slate-700 bg-slate-800 p-1.5 text-red-400 hover:text-red-300"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>

                    <div className="font-mono text-[11px] text-slate-300 tabular-nums">
                      {run.changes.length} change(s) · Resolved {run.resolvedCount} · New {run.newCount}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Selected Experiment Inspector */}
          <div className="lg:col-span-6 rounded-xl border border-slate-800 bg-[#111827] p-5 space-y-4">
            {activeRun && (
              <>
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h2 className="text-sm font-semibold text-slate-100">{activeRun.name}</h2>
                    <div className="font-mono text-xs text-cyan-300">
                      {activeRun.id} · {activeRun.timestamp}
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => onReopenRun(activeRun)}
                    className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500"
                  >
                    Reopen in Counterfactual Lab
                  </button>
                </div>

                <div className="grid grid-cols-1 gap-3 text-xs">
                  <div className="rounded-lg border border-slate-800 bg-[#0B1120] p-3 space-y-1">
                    <div className="font-semibold text-blue-400">Original Baseline</div>
                    <div className="font-mono text-slate-300 tabular-nums">{activeRun.originalOutcomeSummary}</div>
                  </div>
                  <div className="rounded-lg border border-slate-800 bg-[#0B1120] p-3 space-y-1">
                    <div className="font-semibold text-cyan-400">Modified Outcome</div>
                    <div className="font-mono text-slate-200 tabular-nums">{activeRun.modifiedOutcomeSummary}</div>
                  </div>
                </div>

                <div className="space-y-2">
                  <div className="text-xs font-semibold text-slate-200">
                    Applied Perturbations ({activeRun.changes.length})
                  </div>
                  {activeRun.changes.length === 0 ? (
                    <div className="text-xs text-slate-400">Baseline capture (no perturbations applied).</div>
                  ) : (
                    <ul className="space-y-1 text-xs text-slate-300">
                      {activeRun.changes.map((c) => (
                        <li key={c.id} className="rounded border border-slate-800 bg-[#0B1120] px-3 py-1.5">
                          <span className="font-mono text-violet-300">{c.changeType}</span>: {c.summary}
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Side-by-Side Run Comparison */}
      {comparedRuns.length === 2 && (
        <div className="rounded-xl border border-cyan-500/40 bg-[#111827] p-5 space-y-4">
          <div className="flex items-center gap-2 text-sm font-semibold text-cyan-300">
            <ArrowRightLeft className="h-4 w-4" />
            Side-by-Side Experiment Comparison
          </div>
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {comparedRuns.map((run, idx) => (
              <div key={run.id} className="rounded-lg border border-slate-800 bg-[#0B1120] p-4 space-y-2 text-xs">
                <div className="font-semibold text-slate-100">
                  Run {idx + 1}: {run.name}
                </div>
                <div className="font-mono text-slate-400">{run.investigationTitle}</div>
                <div className="font-mono text-cyan-300 tabular-nums">{run.modifiedOutcomeSummary}</div>
                <div className="text-emerald-400 font-mono">
                  Resolved: {run.resolvedCount} · Newly Introduced: {run.newCount}
                </div>
                <div className="text-slate-300">
                  Remaining Hypotheses ({run.modifiedFindingTitles.length}):
                </div>
                <ul className="list-disc pl-4 text-slate-400 space-y-0.5">
                  {run.modifiedFindingTitles.length === 0 ? (
                    <li className="text-emerald-300">All original failure hypotheses resolved</li>
                  ) : (
                    run.modifiedFindingTitles.map((title, tIdx) => <li key={tIdx}>{title}</li>)
                  )}
                </ul>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
