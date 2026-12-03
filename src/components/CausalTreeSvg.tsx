import React, { useMemo, useState } from 'react';
import { Dependency, TraceEvent } from '../engine/types';

interface CausalTreeSvgProps {
  events: TraceEvent[];
  dependencies: Dependency[];
  focalEventId: string;
  selectedEventId: string | null;
  onSelectEvent: (ev: TraceEvent) => void;
}

interface Placement {
  id: string;
  depth: number;
  x: number;
  y: number;
  parentId?: string;
  via?: Dependency;
}

export const CausalTreeSvg: React.FC<CausalTreeSvgProps> = ({
  events,
  dependencies,
  focalEventId,
  selectedEventId,
  onSelectEvent,
}) => {
  const [collapsed, setCollapsed] = useState<Set<string>>(new Set());

  const { placements, eventMap, hasChildren } = useMemo(() => {
    const map = new Map(events.map((e) => [e.id, e]));
    const incoming = new Map<string, Dependency[]>();
    for (const d of dependencies) {
      const list = incoming.get(d.targetEventId) ?? [];
      list.push(d);
      incoming.set(d.targetEventId, list);
    }

    const levels: Placement[][] = [];
    const visited = new Set<string>();

    function walk(nodeId: string, depth: number, parentId?: string, via?: Dependency) {
      if (depth > 5 || visited.has(nodeId) || !map.has(nodeId)) return;
      visited.add(nodeId);
      while (levels.length <= depth) levels.push([]);
      levels[depth].push({ id: nodeId, depth, x: 0, y: 0, parentId, via });
      if (collapsed.has(nodeId)) return;
      for (const dep of incoming.get(nodeId) ?? []) {
        walk(dep.sourceEventId, depth + 1, nodeId, dep);
      }
    }

    if (focalEventId && map.has(focalEventId)) {
      walk(focalEventId, 0);
    }

    const boxW = 180;
    const gapX = 24;
    const gapY = 92;
    const flat: Placement[] = [];
    const maxCols = Math.max(1, ...levels.map((r) => r.length));
    const canvasW = Math.max(720, maxCols * (boxW + gapX) + 48);

    levels.forEach((row, lvl) => {
      const totalW = row.length * boxW + Math.max(0, row.length - 1) * gapX;
      const startX = (canvasW - totalW) / 2;
      row.forEach((p, idx) => {
        p.x = startX + idx * (boxW + gapX);
        p.y = 24 + lvl * gapY;
        flat.push(p);
      });
    });

    return { placements: flat, eventMap: map, hasChildren: incoming };
  }, [events, dependencies, focalEventId, collapsed]);

  const toggleCollapse = (id: string) => {
    setCollapsed((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  if (placements.length === 0) {
    return (
      <div className="rounded-xl border border-slate-800 bg-[#111827] p-8 text-center text-sm text-slate-400">
        Select a focal outcome event to construct the hypothesized Causal Tree.
      </div>
    );
  }

  const maxDepth = Math.max(...placements.map((p) => p.depth));
  const width = Math.max(760, ...placements.map((p) => p.x + 210));
  const height = (maxDepth + 1) * 92 + 56;
  const byId = new Map(placements.map((p) => [p.id, p]));

  return (
    <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-slate-100">Causal Tree Visualizer</h3>
          <p className="text-xs text-slate-400">
            Solid cyan lines denote confirmed input dependencies · Dashed violet lines denote inferred hypotheses
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} data-testid="causal-tree-svg">
          {placements.map((p) => {
            if (!p.parentId || !p.via) return null;
            const parent = byId.get(p.parentId);
            if (!parent) return null;
            const x1 = p.x + 90;
            const y1 = p.y;
            const x2 = parent.x + 90;
            const y2 = parent.y + 54;
            const confirmed = p.via.confirmed;
            return (
              <g key={`${p.id}-${p.parentId}`}>
                <line
                  x1={x1}
                  y1={y1}
                  x2={x2}
                  y2={y2}
                  stroke={confirmed ? '#06B6D4' : '#8B5CF6'}
                  strokeWidth="2"
                  strokeDasharray={confirmed ? undefined : '6 4'}
                />
                <text
                  x={(x1 + x2) / 2}
                  y={(y1 + y2) / 2 - 4}
                  textAnchor="middle"
                  fill={confirmed ? '#67E8F9' : '#C4B5FD'}
                  fontSize="10"
                  fontFamily="Plus Jakarta Sans, sans-serif"
                >
                  {p.via.label} {confirmed ? '(Confirmed)' : '(Inferred)'}
                </text>
              </g>
            );
          })}

          {placements.map((p) => {
            const ev = eventMap.get(p.id);
            if (!ev) return null;
            const isRoot = p.depth === 0;
            const isSelected = ev.id === selectedEventId;
            const childCount = (hasChildren.get(ev.id) ?? []).length;

            return (
              <g key={ev.id}>
                <g
                  role="button"
                  tabIndex={0}
                  aria-label={`Select causal tree node ${ev.id}: ${ev.name}`}
                  onClick={() => onSelectEvent(ev)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') onSelectEvent(ev);
                  }}
                  className="cursor-pointer outline-none"
                >
                  <rect
                    x={p.x}
                    y={p.y}
                    width={180}
                    height={54}
                    rx={8}
                    fill={isRoot ? '#1E3A8A' : '#1E293B'}
                    stroke={isSelected ? '#FFFFFF' : isRoot ? '#38BDF8' : '#475569'}
                    strokeWidth={isSelected ? 2 : 1.2}
                  />
                  <text x={p.x + 10} y={p.y + 18} fill="#F8FAFC" fontSize="11" fontFamily="JetBrains Mono, monospace">
                    {ev.id} {isRoot ? '· Focal' : ''}
                  </text>
                  <text x={p.x + 10} y={p.y + 34} fill="#CBD5E1" fontSize="11">
                    {ev.name.length > 22 ? `${ev.name.slice(0, 20)}..` : ev.name}
                  </text>
                  <text x={p.x + 10} y={p.y + 47} fill="#94A3B8" fontSize="10">
                    {ev.sourceComponent} · {ev.severity}
                  </text>
                </g>

                {childCount > 0 && (
                  <g
                    role="button"
                    tabIndex={0}
                    aria-label={`${collapsed.has(ev.id) ? 'Expand' : 'Collapse'} branch for ${ev.id}`}
                    onClick={() => toggleCollapse(ev.id)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') toggleCollapse(ev.id);
                    }}
                    className="cursor-pointer"
                  >
                    <rect x={p.x + 154} y={p.y + 5} width={20} height={16} rx={4} fill="#0F172A" stroke="#334155" />
                    <text x={p.x + 164} y={p.y + 16} textAnchor="middle" fill="#22D3EE" fontSize="11">
                      {collapsed.has(ev.id) ? '+' : '−'}
                    </text>
                  </g>
                )}
              </g>
            );
          })}
        </svg>
      </div>
    </div>
  );
};
