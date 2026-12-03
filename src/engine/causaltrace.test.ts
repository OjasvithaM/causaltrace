import test from 'node:test';
import assert from 'node:assert/strict';
import {
  BUILT_IN_SCENARIOS,
  LEGACY_ANOMALY_FIXTURE,
  LEGACY_CYCLE_FIXTURE,
} from './scenarios';
import { buildAndAnalyzeGraph, findShortestPath, runBfs, runDfs } from './graph';
import { evaluateRootCauseHypotheses } from './rca';
import {
  applyRemoveDependency,
  applyRemoveEvent,
  applySetComponentState,
  createCounterfactualDraft,
  runCounterfactualComparison,
} from './counterfactual';
import {
  loadWorkspaceState,
  restoreMissingDefaults,
  saveWorkspaceState,
  validateDependencyInput,
  validateEventInput,
  validateInvestigationDraft,
} from './storage';

test('Default scenarios cover E-commerce, Education, and Banking domains as acyclic DAGs', () => {
  assert.equal(BUILT_IN_SCENARIOS.length, 3);
  assert.deepEqual(
    BUILT_IN_SCENARIOS.map((s) => s.investigation.category),
    ['E-commerce', 'Education', 'Banking']
  );

  for (const s of BUILT_IN_SCENARIOS) {
    const analysis = buildAndAnalyzeGraph(s.events, s.dependencies);
    assert.equal(analysis.acyclic, true);
    assert.equal(analysis.cycles.length, 0);
  }

  const ecom = BUILT_IN_SCENARIOS[0];
  const ecomGraph = buildAndAnalyzeGraph(ecom.events, ecom.dependencies);
  assert.equal(runDfs(ecomGraph.outgoing, 'EVT-ECOM-01').includes('EVT-ECOM-05'), true);
  assert.equal(runBfs(ecomGraph.outgoing, 'EVT-ECOM-01').includes('EVT-ECOM-05'), true);
  assert.deepEqual(findShortestPath(ecomGraph.outgoing, 'EVT-ECOM-01', 'EVT-ECOM-05'), [
    'EVT-ECOM-01',
    'EVT-ECOM-02',
    'EVT-ECOM-05',
  ]);
});

test('ATM withdrawal failure flags unresolved settlement without assuming ledger deduction', () => {
  const bank = BUILT_IN_SCENARIOS[2];
  assert.equal(bank.investigation.id, 'INV-BANK-003');
  const findings = evaluateRootCauseHypotheses(bank.events, bank.dependencies, 'EVT-BANK-05');

  assert.equal(findings.some((f) => f.ruleCode === 'RC01_FAILED_PREREQUISITE'), true);
  assert.equal(findings.some((f) => f.ruleCode === 'RC06_UNRESOLVED_OUTCOME'), true);
  const unresolved = findings.find((f) => f.ruleCode === 'RC06_UNRESOLVED_OUTCOME')!;
  assert.match(unresolved.reasonForFlagging.toLowerCase(), /confirmation evidence/);
});

test('Cycle detection blocks topological sorting until cycle edge removed (fixture)', () => {
  const s = LEGACY_CYCLE_FIXTURE;
  const orig = buildAndAnalyzeGraph(s.events, s.dependencies);
  assert.equal(orig.acyclic, false);
  assert.equal(orig.cycles.length > 0, true);
  assert.match(orig.topoExplanation.toLowerCase(), /cycle/);

  let draft = createCounterfactualDraft(s.events, s.dependencies);
  draft = applyRemoveDependency(draft, 'DEP-B03');
  const comparison = runCounterfactualComparison(s.events, s.dependencies, draft, 'EVT-B05');

  assert.equal(comparison.originalAcyclic, false);
  assert.equal(comparison.modifiedAcyclic, true);
  assert.equal(comparison.modifiedCycles.length, 0);
  assert.equal(
    comparison.resolvedFindings.some((f) => f.ruleCode === 'RC04_CYCLIC_DEPENDENCY'),
    true
  );
});

test('Anomaly fixture detects temporal silence, repeated burst, and missing telemetry hypotheses', () => {
  const s = LEGACY_ANOMALY_FIXTURE;
  const findings = evaluateRootCauseHypotheses(s.events, s.dependencies);
  assert.equal(findings.some((f) => f.ruleCode === 'RC02_TEMPORAL_GAP'), true);
  assert.equal(findings.some((f) => f.ruleCode === 'RC03_REPEATED_EVENT_BURST'), true);
  assert.equal(findings.some((f) => f.ruleCode === 'RC05_MISSING_EXPECTED_EVENT'), true);
});

test('Counterfactual state updates and event removal do not mutate baseline scenario', () => {
  const ecom = BUILT_IN_SCENARIOS[0];
  let draft = createCounterfactualDraft(ecom.events, ecom.dependencies);
  draft = applySetComponentState(draft, 'Inventory Service', 'NOMINAL');
  const comparison = runCounterfactualComparison(ecom.events, ecom.dependencies, draft, 'EVT-ECOM-05');

  assert.equal(comparison.originalEvents.length, 5);
  assert.equal(comparison.modifiedEvents.length, 5);
  assert.equal(
    comparison.resolvedFindings.some((f) => f.ruleCode === 'RC01_FAILED_PREREQUISITE'),
    true
  );
  assert.equal(comparison.replaySteps.length >= 4, true);

  let removeDraft = createCounterfactualDraft(ecom.events, ecom.dependencies);
  removeDraft = applyRemoveEvent(removeDraft, 'EVT-ECOM-04');
  const removedCmp = runCounterfactualComparison(ecom.events, ecom.dependencies, removeDraft, 'EVT-ECOM-05');
  assert.equal(removedCmp.originalEvents.length, 5);
  assert.equal(removedCmp.modifiedEvents.length, 4);
});

test('Validation rejects missing fields, duplicate IDs, invalid timestamps, and invalid dependency targets', () => {
  const dupErr = validateEventInput(
    { id: 'EVT-1', name: 'A', sourceComponent: 'Svc', timestamp: '2026-12-01T10:00:00Z' },
    ['EVT-1']
  );
  assert.match(dupErr ?? '', /Duplicate Event ID/i);

  const tsErr = validateEventInput(
    { id: 'EVT-2', name: 'B', sourceComponent: 'Svc', timestamp: 'not-a-date' },
    ['EVT-1']
  );
  assert.match(tsErr ?? '', /invalid ISO-8601/i);

  const depErr = validateDependencyInput({ sourceEventId: 'EVT-1', targetEventId: 'MISSING' }, ['EVT-1']);
  assert.match(depErr ?? '', /does not exist/i);

  const selfDepErr = validateDependencyInput({ sourceEventId: 'EVT-1', targetEventId: 'EVT-1' }, ['EVT-1']);
  assert.match(selfDepErr ?? '', /Self-dependency/i);

  const formErr = validateInvestigationDraft({
    title: '',
    description: 'Desc',
    domain: 'Banking',
    events: [],
    dependencies: [],
  });
  assert.match(formErr ?? '', /title is required/i);
});

test('Storage persistence preserves user scenarios and safely restores missing defaults', () => {
  const mem = new Map<string, string>();
  const mockStorage = {
    getItem: (k: string) => mem.get(k) ?? null,
    setItem: (k: string, v: string) => {
      mem.set(k, v);
    },
  };

  const initial = loadWorkspaceState(mockStorage);
  assert.equal(initial.scenarios.length, 3);

  const customScenario = {
    ...BUILT_IN_SCENARIOS[0],
    investigation: { ...BUILT_IN_SCENARIOS[0].investigation, id: 'INV-CUSTOM-01', title: 'Custom Scenario' },
  };
  const withoutEcom = initial.scenarios.filter((s) => s.investigation.id !== 'INV-ECOM-001');
  saveWorkspaceState(
    {
      seededDefaultVersion: 2,
      scenarios: [...withoutEcom, customScenario],
      experimentRuns: [],
    },
    mockStorage
  );

  const reloaded = loadWorkspaceState(mockStorage);
  assert.equal(reloaded.scenarios.some((s) => s.investigation.id === 'INV-CUSTOM-01'), true);
  const restored = restoreMissingDefaults(reloaded.scenarios);
  assert.equal(restored.some((s) => s.investigation.id === 'INV-ECOM-001'), true);
  assert.equal(restored.some((s) => s.investigation.id === 'INV-CUSTOM-01'), true);
});
