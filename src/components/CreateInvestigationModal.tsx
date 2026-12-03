import React, { useEffect, useState } from 'react';
import { Plus, Trash2, X } from 'lucide-react';
import {
  ComponentState,
  Dependency,
  DependencyType,
  EventType,
  Investigation,
  ScenarioBundle,
  Severity,
  TraceEvent,
} from '../engine/types';
import {
  validateDependencyInput,
  validateEventInput,
  validateInvestigationDraft,
} from '../engine/storage';

interface CreateInvestigationModalProps {
  open: boolean;
  initialBundle?: ScenarioBundle | null;
  onClose: () => void;
  onSave: (bundle: ScenarioBundle, launchImmediately: boolean) => void;
}

const DOMAIN_PRESETS = ['E-commerce', 'Education', 'Banking', 'Healthcare', 'Cloud Infrastructure', 'Custom'];

export const CreateInvestigationModal: React.FC<CreateInvestigationModalProps> = ({
  open,
  initialBundle,
  onClose,
  onSave,
}) => {
  const isEditing = Boolean(initialBundle);

  const [invId, setInvId] = useState('');
  const [title, setTitle] = useState('');
  const [domainChoice, setDomainChoice] = useState('E-commerce');
  const [customDomain, setCustomDomain] = useState('');
  const [status, setStatus] = useState<Investigation['status']>('OPEN');
  const [description, setDescription] = useState('');
  const [notes, setNotes] = useState('');

  const [events, setEvents] = useState<TraceEvent[]>([]);
  const [dependencies, setDependencies] = useState<Dependency[]>([]);
  const [formError, setFormError] = useState<string | null>(null);

  // Event composer state
  const [evId, setEvId] = useState('EVT-01');
  const [evName, setEvName] = useState('');
  const [evComp, setEvComp] = useState('');
  const [evDesc, setEvDesc] = useState('');
  const [evType, setEvType] = useState<EventType>('SERVICE_START');
  const [evSeverity, setEvSeverity] = useState<Severity>('INFO');
  const [evState, setEvState] = useState<ComponentState>('NOMINAL');
  const [evTime, setEvTime] = useState('2026-12-01T12:00:00Z');
  const [editingEvIndex, setEditingEvIndex] = useState<number | null>(null);

  // Dependency composer state
  const [depSource, setDepSource] = useState('');
  const [depTarget, setDepTarget] = useState('');
  const [depType, setDepType] = useState<DependencyType>('TRIGGERS');
  const [depConfirmed, setDepConfirmed] = useState(true);

  useEffect(() => {
    if (!open) return;
    setFormError(null);
    setEditingEvIndex(null);

    if (initialBundle) {
      setInvId(initialBundle.investigation.id);
      setTitle(initialBundle.investigation.title);
      if (DOMAIN_PRESETS.includes(initialBundle.investigation.category)) {
        setDomainChoice(initialBundle.investigation.category);
        setCustomDomain('');
      } else {
        setDomainChoice('Custom');
        setCustomDomain(initialBundle.investigation.category);
      }
      setStatus(initialBundle.investigation.status);
      setDescription(initialBundle.investigation.description);
      setNotes(initialBundle.investigation.notes);
      setEvents(initialBundle.events.map((e) => ({ ...e, relatedEventIds: [...e.relatedEventIds] })));
      setDependencies(initialBundle.dependencies.map((d) => ({ ...d })));
      const nextNum = initialBundle.events.length + 1;
      setEvId(`EVT-C${String(nextNum).padStart(2, '0')}`);
      setEvTime(new Date(Date.parse('2026-12-01T12:00:00Z') + nextNum * 5000).toISOString());
      setDepSource(initialBundle.events[0]?.id ?? '');
      setDepTarget(initialBundle.events[1]?.id ?? '');
    } else {
      const freshId = `INV-USR-${Math.random().toString(36).slice(2, 6).toUpperCase()}`;
      setInvId(freshId);
      setTitle('');
      setDomainChoice('E-commerce');
      setCustomDomain('');
      setStatus('OPEN');
      setDescription('');
      setNotes('');
      setEvents([]);
      setDependencies([]);
      setEvId('EVT-01');
      setEvName('');
      setEvComp('');
      setEvDesc('');
      setEvType('SERVICE_START');
      setEvSeverity('INFO');
      setEvState('NOMINAL');
      setEvTime('2026-12-01T12:00:00Z');
      setDepSource('');
      setDepTarget('');
    }
  }, [open, initialBundle]);

  if (!open) return null;

  const resolvedDomain = domainChoice === 'Custom' ? customDomain.trim() : domainChoice;

  const handleAddOrUpdateEvent = () => {
    const candidate: TraceEvent = {
      id: evId.trim(),
      investigationId: invId,
      name: evName.trim(),
      eventType: evType,
      description: evDesc.trim() || `${evName.trim()} on ${evComp.trim()}`,
      timestamp: evTime.trim(),
      sourceComponent: evComp.trim(),
      severity: evSeverity,
      processId: 'proc-user',
      relatedEventIds: [],
      componentState: evState,
    };

    const existingIds = events.map((e) => e.id);
    const ignoreId = editingEvIndex !== null ? events[editingEvIndex]?.id : undefined;
    const err = validateEventInput(candidate, existingIds, ignoreId);
    if (err) {
      setFormError(err);
      return;
    }

    const normalized: TraceEvent = {
      ...candidate,
      timestamp: new Date(Date.parse(candidate.timestamp)).toISOString(),
    };

    let nextEvents: TraceEvent[];
    if (editingEvIndex !== null) {
      const previousId = events[editingEvIndex].id;
      nextEvents = events.map((e, i) => (i === editingEvIndex ? normalized : e));
      if (previousId !== normalized.id) {
        setDependencies((prev) =>
          prev.map((d) => ({
            ...d,
            sourceEventId: d.sourceEventId === previousId ? normalized.id : d.sourceEventId,
            targetEventId: d.targetEventId === previousId ? normalized.id : d.targetEventId,
          }))
        );
      }
      setEditingEvIndex(null);
    } else {
      nextEvents = [...events, normalized];
    }

    setEvents(nextEvents);
    setFormError(null);

    const nextSeq = nextEvents.length + 1;
    setEvId(`EVT-${String(nextSeq).padStart(2, '0')}`);
    setEvName('');
    setEvDesc('');
    setEvTime(new Date(Date.parse(normalized.timestamp) + 4000).toISOString());

    if (nextEvents.length >= 2) {
      setDepSource(nextEvents[nextEvents.length - 2].id);
      setDepTarget(nextEvents[nextEvents.length - 1].id);
    }
  };

  const handleEditRow = (idx: number) => {
    const ev = events[idx];
    setEditingEvIndex(idx);
    setEvId(ev.id);
    setEvName(ev.name);
    setEvComp(ev.sourceComponent);
    setEvDesc(ev.description);
    setEvType(ev.eventType);
    setEvSeverity(ev.severity);
    setEvState(ev.componentState);
    setEvTime(ev.timestamp);
    setFormError(null);
  };

  const handleRemoveEvent = (id: string) => {
    setEvents((prev) => prev.filter((e) => e.id !== id));
    setDependencies((prev) => prev.filter((d) => d.sourceEventId !== id && d.targetEventId !== id));
    if (editingEvIndex !== null) setEditingEvIndex(null);
  };

  const handleAddDependency = () => {
    const validIds = events.map((e) => e.id);
    const err = validateDependencyInput({ sourceEventId: depSource, targetEventId: depTarget }, validIds);
    if (err) {
      setFormError(err);
      return;
    }
    const alreadyExists = dependencies.some(
      (d) => d.sourceEventId === depSource && d.targetEventId === depTarget && d.dependencyType === depType
    );
    if (alreadyExists) {
      setFormError(`Dependency ${depSource} -> ${depTarget} (${depType}) is already added.`);
      return;
    }

    const labelMap: Record<DependencyType, string> = {
      PRECEDES: 'Precedes',
      TRIGGERS: 'Triggers',
      REQUIRES: 'Requires',
      BLOCKS: 'Blocks',
      INFERRED_CORRELATION: 'Inferred Correlation',
    };

    const nextDep: Dependency = {
      id: `DEP-${String(dependencies.length + 1).padStart(2, '0')}`,
      investigationId: invId,
      sourceEventId: depSource,
      targetEventId: depTarget,
      dependencyType: depType,
      confirmed: depConfirmed,
      weight: depConfirmed ? 0.95 : 0.65,
      label: labelMap[depType],
      notes: depConfirmed ? 'Confirmed link' : 'Inferred hypothesis link',
    };
    setDependencies((prev) => [...prev, nextDep]);
    setFormError(null);
  };

  const handleSubmit = (launchImmediately: boolean) => {
    const err = validateInvestigationDraft({
      title,
      description,
      domain: resolvedDomain,
      events,
      dependencies,
    });
    if (err) {
      setFormError(err);
      return;
    }

    const now = new Date().toISOString();
    const sortedEvents = [...events].sort((a, b) => Date.parse(a.timestamp) - Date.parse(b.timestamp));

    const bundle: ScenarioBundle = {
      investigation: {
        id: invId,
        title: title.trim(),
        description: description.trim(),
        category: resolvedDomain,
        status: launchImmediately ? 'ANALYZED' : status,
        notes: notes.trim(),
        createdAt: initialBundle?.investigation.createdAt ?? now,
        updatedAt: now,
      },
      events: sortedEvents.map((e) => ({ ...e, investigationId: invId })),
      dependencies: dependencies.map((d) => ({ ...d, investigationId: invId })),
    };

    onSave(bundle, launchImmediately);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/80 p-4 backdrop-blur-sm overflow-y-auto"
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-inv-title"
    >
      <div className="w-full max-w-4xl max-h-[92vh] flex flex-col rounded-xl border border-slate-700 bg-[#0F172A] shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-slate-800 px-6 py-4 shrink-0">
          <div>
            <h2 id="create-inv-title" className="text-base font-semibold text-slate-100">
              {isEditing ? `Edit Investigation (${invId})` : 'Create New Investigation'}
            </h2>
            <p className="text-xs text-slate-400">
              Define your domain scenario, sequence events, link dependencies, and launch automated causal reconstruction
            </p>
          </div>
          <button
            type="button"
            aria-label="Close modal"
            onClick={onClose}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-800 hover:text-slate-100"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-6 space-y-6">
          {formError && (
            <div
              role="alert"
              className="rounded-lg border border-red-500/40 bg-red-950/50 px-3.5 py-2.5 text-xs text-red-200"
            >
              {formError}
            </div>
          )}

          {/* Investigation Metadata */}
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            <div className="md:col-span-2">
              <label htmlFor="modal-inv-title" className="block text-xs text-slate-300 mb-1">
                Scenario Title *
              </label>
              <input
                id="modal-inv-title"
                type="text"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g. Hospital Lab Report Sync Delay"
                className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-2 text-xs text-slate-100"
              />
            </div>

            <div>
              <label htmlFor="modal-inv-domain" className="block text-xs text-slate-300 mb-1">
                Domain *
              </label>
              <select
                id="modal-inv-domain"
                value={domainChoice}
                onChange={(e) => setDomainChoice(e.target.value)}
                className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-2 text-xs text-slate-100"
              >
                {DOMAIN_PRESETS.map((d) => (
                  <option key={d} value={d}>
                    {d}
                  </option>
                ))}
              </select>
            </div>

            {domainChoice === 'Custom' && (
              <div className="md:col-span-3">
                <label htmlFor="modal-custom-domain" className="block text-xs text-slate-300 mb-1">
                  Custom Domain Name *
                </label>
                <input
                  id="modal-custom-domain"
                  type="text"
                  value={customDomain}
                  onChange={(e) => setCustomDomain(e.target.value)}
                  placeholder="e.g. Retail Supply Chain, Aviation, Logistics"
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-2 text-xs text-slate-100"
                />
              </div>
            )}

            <div className="md:col-span-2">
              <label htmlFor="modal-inv-desc" className="block text-xs text-slate-300 mb-1">
                Problem Description *
              </label>
              <textarea
                id="modal-inv-desc"
                rows={2}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Describe what happened, what failed, and what evidence is missing or observed."
                className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-2 text-xs text-slate-100"
              />
            </div>

            <div>
              <label htmlFor="modal-inv-notes" className="block text-xs text-slate-300 mb-1">
                Notes / Supporting Evidence
              </label>
              <textarea
                id="modal-inv-notes"
                rows={2}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                placeholder="Optional hypothesis notes or log references"
                className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-3 py-2 text-xs text-slate-100"
              />
            </div>
          </div>

          {/* Events Builder */}
          <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-cyan-300">
                1. Scenario Events ({events.length})
              </h3>
              <span className="text-xs text-slate-400">
                Add chronological events with unique IDs and status (NOMINAL, DEGRADED, FAILED, PENDING)
              </span>
            </div>

            <div className="grid grid-cols-1 gap-2.5 md:grid-cols-6">
              <div>
                <label htmlFor="m-ev-id" className="block text-[11px] text-slate-400 mb-1">
                  Event ID *
                </label>
                <input
                  id="m-ev-id"
                  type="text"
                  value={evId}
                  onChange={(e) => setEvId(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                />
              </div>
              <div className="md:col-span-2">
                <label htmlFor="m-ev-name" className="block text-[11px] text-slate-400 mb-1">
                  Event Name *
                </label>
                <input
                  id="m-ev-name"
                  type="text"
                  value={evName}
                  onChange={(e) => setEvName(e.target.value)}
                  placeholder="e.g. Payment gateway times out"
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 text-xs text-slate-100"
                />
              </div>
              <div className="md:col-span-2">
                <label htmlFor="m-ev-comp" className="block text-[11px] text-slate-400 mb-1">
                  Component / Service *
                </label>
                <input
                  id="m-ev-comp"
                  type="text"
                  value={evComp}
                  onChange={(e) => setEvComp(e.target.value)}
                  placeholder="e.g. Payment Gateway"
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 text-xs text-slate-100"
                />
              </div>
              <div>
                <label htmlFor="m-ev-status" className="block text-[11px] text-slate-400 mb-1">
                  Status
                </label>
                <select
                  id="m-ev-status"
                  value={evState}
                  onChange={(e) => setEvState(e.target.value as ComponentState)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="NOMINAL">NOMINAL</option>
                  <option value="DEGRADED">DEGRADED</option>
                  <option value="FAILED">FAILED</option>
                  <option value="PENDING">PENDING</option>
                </select>
              </div>
              <div>
                <label htmlFor="m-ev-sev" className="block text-[11px] text-slate-400 mb-1">
                  Severity
                </label>
                <select
                  id="m-ev-sev"
                  value={evSeverity}
                  onChange={(e) => setEvSeverity(e.target.value as Severity)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="INFO">INFO</option>
                  <option value="LOW">LOW</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="HIGH">HIGH</option>
                  <option value="CRITICAL">CRITICAL</option>
                </select>
              </div>
              <div>
                <label htmlFor="m-ev-type" className="block text-[11px] text-slate-400 mb-1">
                  Event Type
                </label>
                <select
                  id="m-ev-type"
                  value={evType}
                  onChange={(e) => setEvType(e.target.value as EventType)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="SERVICE_START">SERVICE_START</option>
                  <option value="DEPENDENCY_CHECK">DEPENDENCY_CHECK</option>
                  <option value="STATE_CHANGE">STATE_CHANGE</option>
                  <option value="TIMEOUT">TIMEOUT</option>
                  <option value="ERROR">ERROR</option>
                  <option value="RESOURCE_LOCK">RESOURCE_LOCK</option>
                  <option value="HEARTBEAT">HEARTBEAT</option>
                </select>
              </div>
              <div className="md:col-span-2">
                <label htmlFor="m-ev-time" className="block text-[11px] text-slate-400 mb-1">
                  UTC Timestamp (ISO-8601) *
                </label>
                <input
                  id="m-ev-time"
                  type="text"
                  value={evTime}
                  onChange={(e) => setEvTime(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2.5 py-1.5 font-mono text-xs text-slate-100"
                />
              </div>
              <div className="md:col-span-2 flex items-end">
                <button
                  type="button"
                  onClick={handleAddOrUpdateEvent}
                  className="inline-flex w-full items-center justify-center gap-1.5 rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500"
                >
                  <Plus className="h-3.5 w-3.5" />
                  {editingEvIndex !== null ? 'Update Event' : 'Add Event to Scenario'}
                </button>
              </div>
            </div>

            {events.length > 0 && (
              <div className="overflow-x-auto rounded-lg border border-slate-800">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[#0F172A] text-slate-400">
                    <tr>
                      <th className="px-3 py-2">ID</th>
                      <th className="px-3 py-2">Name</th>
                      <th className="px-3 py-2">Component</th>
                      <th className="px-3 py-2">Status</th>
                      <th className="px-3 py-2">Timestamp</th>
                      <th className="px-3 py-2 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {events.map((ev, idx) => (
                      <tr key={ev.id} className="hover:bg-slate-800/40">
                        <td className="px-3 py-1.5 font-mono text-cyan-300">{ev.id}</td>
                        <td className="px-3 py-1.5 text-slate-100">{ev.name}</td>
                        <td className="px-3 py-1.5 font-mono text-slate-300">{ev.sourceComponent}</td>
                        <td className="px-3 py-1.5 font-mono text-slate-200">
                          {ev.componentState} · {ev.severity}
                        </td>
                        <td className="px-3 py-1.5 font-mono text-slate-400">{ev.timestamp}</td>
                        <td className="px-3 py-1.5 text-right space-x-2">
                          <button
                            type="button"
                            onClick={() => handleEditRow(idx)}
                            className="text-xs text-cyan-300 hover:underline"
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            aria-label={`Remove event ${ev.id}`}
                            onClick={() => handleRemoveEvent(ev.id)}
                            className="text-xs text-red-400 hover:text-red-300"
                          >
                            <Trash2 className="inline h-3.5 w-3.5" />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* Dependencies Builder */}
          <div className="rounded-xl border border-slate-800 bg-[#111827] p-4 space-y-3">
            <h3 className="text-xs font-semibold uppercase tracking-wider text-violet-300">
              2. Event Dependencies ({dependencies.length})
            </h3>
            <div className="grid grid-cols-1 gap-2.5 md:grid-cols-5">
              <div>
                <label htmlFor="m-dep-src" className="block text-[11px] text-slate-400 mb-1">
                  Source Event
                </label>
                <select
                  id="m-dep-src"
                  value={depSource}
                  onChange={(e) => setDepSource(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="">Select source...</option>
                  {events.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.id} · {e.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="m-dep-tgt" className="block text-[11px] text-slate-400 mb-1">
                  Target Event
                </label>
                <select
                  id="m-dep-tgt"
                  value={depTarget}
                  onChange={(e) => setDepTarget(e.target.value)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="">Select target...</option>
                  {events.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.id} · {e.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="m-dep-type" className="block text-[11px] text-slate-400 mb-1">
                  Relationship Type
                </label>
                <select
                  id="m-dep-type"
                  value={depType}
                  onChange={(e) => setDepType(e.target.value as DependencyType)}
                  className="w-full rounded-lg border border-slate-700 bg-[#0B1120] px-2 py-1.5 font-mono text-xs text-slate-100"
                >
                  <option value="PRECEDES">PRECEDES</option>
                  <option value="TRIGGERS">TRIGGERS</option>
                  <option value="REQUIRES">REQUIRES</option>
                  <option value="BLOCKS">BLOCKS</option>
                  <option value="INFERRED_CORRELATION">INFERRED_CORRELATION</option>
                </select>
              </div>
              <label className="flex items-center gap-2 pt-5 text-xs text-slate-300">
                <input
                  type="checkbox"
                  checked={depConfirmed}
                  onChange={(e) => setDepConfirmed(e.target.checked)}
                  className="rounded border-slate-600 bg-[#0B1120]"
                />
                Confirmed Evidence
              </label>
              <div className="flex items-end">
                <button
                  type="button"
                  onClick={handleAddDependency}
                  disabled={events.length < 2}
                  className="w-full rounded-lg border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs text-slate-200 hover:bg-slate-700 disabled:opacity-40"
                >
                  Link Dependency
                </button>
              </div>
            </div>

            {dependencies.length > 0 && (
              <div className="space-y-1.5 text-xs">
                {dependencies.map((d) => (
                  <div
                    key={d.id}
                    className="flex items-center justify-between rounded-lg border border-slate-800 bg-[#0B1120] px-3 py-1.5"
                  >
                    <span className="font-mono text-slate-200">
                      {d.sourceEventId} -&gt; {d.targetEventId} · {d.dependencyType} ·{' '}
                      {d.confirmed ? 'Confirmed' : 'Inferred'}
                    </span>
                    <button
                      type="button"
                      aria-label={`Remove dependency ${d.id}`}
                      onClick={() => setDependencies((prev) => prev.filter((item) => item.id !== d.id))}
                      className="text-red-400 hover:text-red-300"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        {/* Footer */}
        <div className="flex flex-wrap items-center justify-end gap-3 border-t border-slate-800 px-6 py-4 shrink-0">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700"
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={() => handleSubmit(false)}
            className="rounded-lg border border-cyan-500/40 bg-cyan-950/40 px-4 py-2 text-xs font-medium text-cyan-200 hover:bg-cyan-900/50"
          >
            Save Scenario
          </button>
          <button
            type="button"
            onClick={() => handleSubmit(true)}
            className="rounded-lg bg-blue-600 px-4 py-2 text-xs font-medium text-white hover:bg-blue-500"
          >
            Launch Investigation
          </button>
        </div>
      </div>
    </div>
  );
};
