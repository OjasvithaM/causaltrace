import { Dependency, TraceEvent } from './types';

export interface GraphAnalysisResult {
  nodeIds: string[];
  outgoing: Record<string, Dependency[]>;
  incoming: Record<string, Dependency[]>;
  cycles: string[][];
  suspiciousEdgeIds: string[];
  acyclic: boolean;
  topoOrder: string[];
  blockedNodeIds: string[];
  topoExplanation: string;
}

export function buildAndAnalyzeGraph(events: TraceEvent[], dependencies: Dependency[]): GraphAnalysisResult {
  const nodeIds = events.map((e) => e.id);
  const eventMap = new Map(events.map((e) => [e.id, e]));
  const outgoing: Record<string, Dependency[]> = {};
  const incoming: Record<string, Dependency[]> = {};

  for (const id of nodeIds) {
    outgoing[id] = [];
    incoming[id] = [];
  }

  for (const dep of dependencies) {
    if (eventMap.has(dep.sourceEventId) && eventMap.has(dep.targetEventId)) {
      outgoing[dep.sourceEventId].push(dep);
      incoming[dep.targetEventId].push(dep);
    }
  }

  const cycles = detectCycles(nodeIds, outgoing);
  const suspiciousEdgeIds = new Set<string>();

  for (const dep of dependencies) {
    const src = eventMap.get(dep.sourceEventId);
    const tgt = eventMap.get(dep.targetEventId);
    if (!src || !tgt) {
      suspiciousEdgeIds.add(dep.id);
      continue;
    }
    if (src.id === tgt.id) {
      suspiciousEdgeIds.add(dep.id);
    }
    if (Date.parse(src.timestamp) > Date.parse(tgt.timestamp) && dep.dependencyType !== 'BLOCKS') {
      suspiciousEdgeIds.add(dep.id);
    }
    for (const cycle of cycles) {
      for (let i = 0; i < cycle.length - 1; i++) {
        if (cycle[i] === dep.sourceEventId && cycle[i + 1] === dep.targetEventId) {
          suspiciousEdgeIds.add(dep.id);
        }
      }
    }
  }

  const topo = topologicalSort(nodeIds, outgoing);
  return {
    nodeIds,
    outgoing,
    incoming,
    cycles,
    suspiciousEdgeIds: Array.from(suspiciousEdgeIds),
    acyclic: topo.acyclic,
    topoOrder: topo.ordered,
    blockedNodeIds: topo.blocked,
    topoExplanation: topo.explanation,
  };
}

export function runDfs(outgoing: Record<string, Dependency[]>, startId: string): string[] {
  if (!outgoing[startId]) return [];
  const visited = new Set<string>();
  const order: string[] = [];
  const stack = [startId];
  while (stack.length > 0) {
    const cur = stack.pop()!;
    if (visited.has(cur)) continue;
    visited.add(cur);
    order.push(cur);
    const edges = [...(outgoing[cur] ?? [])].reverse();
    for (const e of edges) {
      if (!visited.has(e.targetEventId)) stack.push(e.targetEventId);
    }
  }
  return order;
}

export function runBfs(outgoing: Record<string, Dependency[]>, startId: string): string[] {
  if (!outgoing[startId]) return [];
  const visited = new Set<string>([startId]);
  const order: string[] = [];
  const queue = [startId];
  while (queue.length > 0) {
    const cur = queue.shift()!;
    order.push(cur);
    for (const e of outgoing[cur] ?? []) {
      if (!visited.has(e.targetEventId)) {
        visited.add(e.targetEventId);
        queue.push(e.targetEventId);
      }
    }
  }
  return order;
}

export function findShortestPath(
  outgoing: Record<string, Dependency[]>,
  sourceId: string,
  targetId: string
): string[] {
  if (!outgoing[sourceId] || !outgoing[targetId]) return [];
  if (sourceId === targetId) return [sourceId];
  const visited = new Set<string>([sourceId]);
  const parent = new Map<string, string>();
  const queue = [sourceId];

  while (queue.length > 0) {
    const cur = queue.shift()!;
    for (const e of outgoing[cur] ?? []) {
      const next = e.targetEventId;
      if (!visited.has(next)) {
        visited.add(next);
        parent.set(next, cur);
        if (next === targetId) {
          const path: string[] = [];
          let step: string | undefined = targetId;
          while (step) {
            path.push(step);
            step = parent.get(step);
          }
          return path.reverse();
        }
        queue.push(next);
      }
    }
  }
  return [];
}

export function findAncestors(incoming: Record<string, Dependency[]>, targetId: string): Set<string> {
  const ancestors = new Set<string>();
  const stack = [targetId];
  while (stack.length > 0) {
    const cur = stack.pop()!;
    for (const edge of incoming[cur] ?? []) {
      if (!ancestors.has(edge.sourceEventId)) {
        ancestors.add(edge.sourceEventId);
        stack.push(edge.sourceEventId);
      }
    }
  }
  return ancestors;
}

function detectCycles(nodeIds: string[], outgoing: Record<string, Dependency[]>): string[][] {
  const WHITE = 0;
  const GRAY = 1;
  const BLACK = 2;
  const color: Record<string, number> = {};
  nodeIds.forEach((id) => (color[id] = WHITE));
  const stack: string[] = [];
  const cycles: string[][] = [];
  const seen = new Set<string>();

  function dfs(u: string) {
    color[u] = GRAY;
    stack.push(u);
    for (const e of outgoing[u] ?? []) {
      const v = e.targetEventId;
      if (color[v] === GRAY) {
        const idx = stack.indexOf(v);
        if (idx >= 0) {
          const cycle = [...stack.slice(idx), v];
          const ring = cycle.slice(0, -1);
          let minIdx = 0;
          for (let i = 1; i < ring.length; i++) {
            if (ring[i] < ring[minIdx]) minIdx = i;
          }
          const sig = ring.map((_, i) => ring[(minIdx + i) % ring.length]).join('->');
          if (!seen.has(sig)) {
            seen.add(sig);
            cycles.push(cycle);
          }
        }
      } else if (color[v] === WHITE) {
        dfs(v);
      }
    }
    stack.pop();
    color[u] = BLACK;
  }

  for (const id of nodeIds) {
    if (color[id] === WHITE) dfs(id);
  }
  return cycles;
}

function topologicalSort(nodeIds: string[], outgoing: Record<string, Dependency[]>) {
  const inDegree: Record<string, number> = {};
  nodeIds.forEach((id) => (inDegree[id] = 0));
  for (const id of nodeIds) {
    for (const e of outgoing[id] ?? []) {
      inDegree[e.targetEventId] = (inDegree[e.targetEventId] ?? 0) + 1;
    }
  }

  const ready = nodeIds.filter((id) => inDegree[id] === 0).sort();
  const ordered: string[] = [];

  while (ready.length > 0) {
    const cur = ready.shift()!;
    ordered.push(cur);
    for (const e of outgoing[cur] ?? []) {
      inDegree[e.targetEventId] -= 1;
      if (inDegree[e.targetEventId] === 0) {
        ready.push(e.targetEventId);
        ready.sort();
      }
    }
  }

  if (ordered.length === nodeIds.length) {
    return {
      acyclic: true,
      ordered,
      blocked: [],
      explanation: `Valid DAG: complete topological ordering computed for ${ordered.length} event nodes.`,
    };
  }

  const blocked = nodeIds.filter((id) => inDegree[id] > 0);
  return {
    acyclic: false,
    ordered,
    blocked,
    explanation: `Topological sorting cannot produce a complete ordering because ${blocked.length} node(s) (${blocked.join(', ')}) belong to or depend on a directed cycle with in-degree > 0.`,
  };
}
