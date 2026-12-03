import React, { useMemo, useState } from 'react';
import { TraceEvent } from '../engine/types';

interface TimelineSvgProps {
  events: TraceEvent[];
  selectedEventId: string | null;
  onSelectEvent: (ev: TraceEvent) => void;
}

const SEVERITY_FILL: Record<string, string> = {
  CRITICAL: '#EF4444',
  HIGH: '#F59E0B',
  MEDIUM: '#8B5CF6',
  LOW: '#3B82F6',
  INFO: '#06B6D4',
};

export const TimelineSvg: React.FC<TimelineSvgProps> = ({
  events,
  selectedEventId,
  onSelectEvent,
}) => {
  const [zoom, setZoom] = useState(1);

  const sorted = useMemo(
    () => [...events].sort((a, b) => Date.parse(a.timestamp) - Date.parse(b.timestamp)),
    [events]
  );

  const components = useMemo(() => {
    const list: string[] = [];
    for (const e of sorted) {
      if (!list.includes(e.sourceComponent)) list.push(e.sourceComponent);
    }
    return list;
  }, [sorted]);

  if (sorted.length === 0) {
    return (
      <div className="rounded-xl border border-slate-800 bg-[#111827] p-8 text-center text-sm text-slate-400">
        No events match the active filters. Add or reset events to render the timeline.
      </div>
    );
  }

  const width = Math.round(860 * zoom);
  const height = Math.max(240, components.length * 46 + 80);
  const leftPad = 148;
  const rightPad = 48;
  const usableW = Math.max(200, width - leftPad - rightPad);
  const axisY = height - 38;

  const t0 = Date.parse(sorted[0].timestamp);
  const tMax = Math.max(t0 + 1000, Date.parse(sorted[sorted.length - 1].timestamp));

  return (
    <div className="rounded-xl border border-slate-800 bg-[#111827] p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-sm font-semibold text-slate-100">Chronological Event Timeline</h3>
          <p className="text-xs text-slate-400">
            Component swimlanes ordered by UTC timestamp · Click any event marker to inspect details
          </p>
        </div>
        <div className="flex items-center gap-1 rounded-lg bg-[#0B1120] p-1 border border-slate-800">
          <button
            type="button"
            onClick={() => setZoom((z) => Math.max(1, Number((z - 0.25).toFixed(2))))}
            className="rounded-md px-2.5 py-1 text-xs font-medium text-slate-300 hover:bg-slate-800 whitespace-nowrap shrink-0"
          >
            Zoom Out
          </button>
          <span className="px-2 font-mono text-xs text-slate-400 tabular-nums">{zoom.toFixed(2)}x</span>
          <button
            type="button"
            onClick={() => setZoom((z) => Math.min(2.5, Number((z + 0.25).toFixed(2))))}
            className="rounded-md px-2.5 py-1 text-xs font-medium text-slate-300 hover:bg-slate-800 whitespace-nowrap shrink-0"
          >
            Zoom In
          </button>
        </div>
      </div>

      <div className="overflow-x-auto">
        <svg
          width={width}
          height={height}
          viewBox={`0 0 ${width} ${height}`}
          className="block"
          data-testid="timeline-svg"
        >
          <line x1={leftPad - 12} y1={axisY} x2={width - 20} y2={axisY} stroke="#334155" strokeWidth="1.5" />

          {components.map((comp, idx) => {
            const y = 32 + idx * 46;
            return (
              <g key={comp}>
                <line x1={leftPad - 12} y1={y} x2={width - 20} y2={y} stroke="#1E293B" strokeWidth="1" />
                <text x={12} y={y + 4} fill="#94A3B8" fontSize="11" fontFamily="JetBrains Mono, monospace">
                  {comp}
                </text>
              </g>
            );
          })}

          {sorted.map((ev) => {
            const ratio = (Date.parse(ev.timestamp) - t0) / (tMax - t0);
            const x = leftPad + ratio * usableW;
            const lane = components.indexOf(ev.sourceComponent);
            const y = 32 + lane * 46;
            const isSelected = ev.id === selectedEventId;
            const r = ev.severity === 'CRITICAL' || ev.severity === 'HIGH' ? 8 : 6;
            const fill = SEVERITY_FILL[ev.severity] ?? '#06B6D4';
            const timeShort = ev.timestamp.slice(11, 19);

            return (
              <g
                key={ev.id}
                role="button"
                tabIndex={0}
                aria-label={`Inspect event ${ev.id}: ${ev.name}`}
                onClick={() => onSelectEvent(ev)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') onSelectEvent(ev);
                }}
                className="cursor-pointer outline-none"
              >
                <line x1={x} y1={y + r} x2={x} y2={axisY} stroke="#334155" strokeDasharray="3 3" />
                {isSelected && <circle cx={x} cy={y} r={r + 5} fill="rgba(56, 189, 248, 0.24)" />}
                <circle cx={x} cy={y} r={r} fill={fill} stroke={isSelected ? '#FFFFFF' : '#0F172A'} strokeWidth="2" />
                <text
                  x={x}
                  y={y - r - 6}
                  textAnchor="middle"
                  fill="#E2E8F0"
                  fontSize="10"
                  fontFamily="JetBrains Mono, monospace"
                >
                  {ev.id}
                </text>
                <text
                  x={x}
                  y={axisY + 16}
                  textAnchor="middle"
                  fill="#64748B"
                  fontSize="10"
                  fontFamily="JetBrains Mono, monospace"
                >
                  {timeShort}
                </text>
              </g>
            );
          })}
        </svg>
      </div>
    </div>
  );
};
