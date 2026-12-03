import React, { useMemo } from 'react';
import { Dependency, TraceEvent } from '../engine/types';

interface DependencyGraphSvgProps {
  events: TraceEvent[];
  dependencies: Dependency[];
  suspiciousEdgeIds: string[];
  highlightedPath: string[];
  selectedNodeId: string | null;
  onSelectNode: (id: string) => void;
}

export const DependencyGraphSvg: React.FC<DependencyGraphSvgProps> = ({
  events,
  dependencies,
  suspiciousEdgeIds,
  highlightedPath,
  selectedNodeId,
  onSelectNode,
}) => {
  const width = 760;
  const height = 380;

  const positions = useMemo(() => {
    const pos = new Map<string, { x: number; y: number }>();
    const n = events.length;
    if (n === 0) return pos;
    const cx = width / 2;
    const cy = height / 2;
    const rx = 250;
    const ry = 132;
    events.forEach((ev, i) => {
      const angle = (2 * Math.PI * i) / n - Math.PI / 2;
      pos.set(ev.id, {
        x: cx + rx * Math.cos(angle),
        y: cy + ry * Math.sin(angle),
      });
    });
    return pos;
  }, [events]);

  const highlightSet = useMemo(() => new Set(highlightedPath), [highlightedPath]);
  const suspiciousSet = useMemo(() => new Set(suspiciousEdgeIds), [suspiciousEdgeIds]);

  if (events.length === 0) {
    return (
      <div className="rounded-xl border border-slate-800 bg-[#111827] p-8 text-center text-sm text-slate-400">
        No events available for dependency graph construction.
      </div>
    );
  }

  return (
    <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-sm font-semibold text-slate-100">Directed Dependency Graph</h3>
          <p className="text-xs text-slate-400">
            Red edges mark cyclic or suspicious dependencies · Cyan nodes highlight active DFS/BFS traversal paths
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} className="mx-auto block" data-testid="dependency-graph-svg">
          <defs>
            <marker id="arrow-blue" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
              <path d="M0,0 L8,4 L0,8 Z" fill="#3B82F6" />
            </marker>
            <marker id="arrow-cyan" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
              <path d="M0,0 L8,4 L0,8 Z" fill="#06B6D4" />
            </marker>
            <marker id="arrow-red" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
              <path d="M0,0 L8,4 L0,8 Z" fill="#EF4444" />
            </marker>
            <marker id="arrow-violet" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto">
              <path d="M0,0 L8,4 L0,8 Z" fill="#8B5CF6" />
            </marker>
          </defs>

          {dependencies.map((dep) => {
            const p1 = positions.get(dep.sourceEventId);
            const p2 = positions.get(dep.targetEventId);
            if (!p1 || !p2) return null;
            const dx = p2.x - p1.x;
            const dy = p2.y - p1.y;
            const dist = Math.max(1, Math.hypot(dx, dy));
            const r = 28;
            const sx = p1.x + (dx / dist) * r;
            const sy = p1.y + (dy / dist) * r;
            const ex = p2.x - (dx / dist) * r;
            const ey = p2.y - (dy / dist) * r;

            const isSuspicious = suspiciousSet.has(dep.id);
            const isPath = highlightSet.has(dep.sourceEventId) && highlightSet.has(dep.targetEventId);
            const stroke = isSuspicious
              ? '#EF4444'
              : isPath
              ? '#06B6D4'
              : dep.confirmed
              ? '#3B82F6'
              : '#8B5CF6';
            const marker = isSuspicious
              ? 'url(#arrow-red)'
              : isPath
              ? 'url(#arrow-cyan)'
              : dep.confirmed
              ? 'url(#arrow-blue)'
              : 'url(#arrow-violet)';

            return (
              <g key={dep.id}>
                <line
                  x1={sx}
                  y1={sy}
                  x2={ex}
                  y2={ey}
                  stroke={stroke}
                  strokeWidth={isSuspicious || isPath ? 2.4 : 1.5}
                  strokeDasharray={dep.confirmed ? undefined : '5 4'}
                  markerEnd={marker}
                />
                <text
                  x={(sx + ex) / 2}
                  y={(sy + ey) / 2 - 5}
                  textAnchor="middle"
                  fill={isSuspicious ? '#FCA5A5' : '#94A3B8'}
                  fontSize="10"
                >
                  {dep.label}
                </text>
              </g>
            );
          })}

          {events.map((ev) => {
            const p = positions.get(ev.id);
            if (!p) return null;
            const isSelected = ev.id === selectedNodeId;
            const isHighlighted = highlightSet.has(ev.id);
            const ringColor =
              ev.componentState === 'PENDING'
                ? '#F59E0B'
                : ev.componentState === 'FAILED' || ev.severity === 'CRITICAL'
                ? '#EF4444'
                : ev.componentState === 'DEGRADED' || ev.severity === 'HIGH'
                ? '#F59E0B'
                : '#3B82F6';

            return (
              <g
                key={ev.id}
                role="button"
                tabIndex={0}
                aria-label={`Select graph node ${ev.id}: ${ev.name}`}
                onClick={() => onSelectNode(ev.id)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') onSelectNode(ev.id);
                }}
                className="cursor-pointer outline-none"
              >
                {(isSelected || isHighlighted) && (
                  <circle cx={p.x} cy={p.y} r={34} fill="rgba(6, 182, 212, 0.18)" />
                )}
                <circle
                  cx={p.x}
                  cy={p.y}
                  r={26}
                  fill="#1E293B"
                  stroke={isSelected ? '#FFFFFF' : isHighlighted ? '#06B6D4' : ringColor}
                  strokeWidth={isSelected ? 2.6 : 2}
                  strokeDasharray={ev.componentState === 'PENDING' ? '4 3' : undefined}
                />
                <text
                  x={p.x}
                  y={p.y + 4}
                  textAnchor="middle"
                  fill="#F1F5F9"
                  fontSize="10"
                  fontFamily="JetBrains Mono, monospace"
                >
                  {ev.id}
                </text>
                <text x={p.x} y={p.y + 40} textAnchor="middle" fill="#94A3B8" fontSize="10">
                  {ev.sourceComponent}
                </text>
              </g>
            );
          })}
        </svg>
      </div>
    </div>
  );
};
