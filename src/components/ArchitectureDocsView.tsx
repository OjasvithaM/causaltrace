import React, { useState } from 'react';

const docFiles = import.meta.glob('/causaltrace-java/{README.md,docs/*}', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

const DOC_TABS = [
  { key: '/causaltrace-java/docs/ARCHITECTURE.md', label: 'Architecture' },
  { key: '/causaltrace-java/docs/DATABASE_SCHEMA.sql', label: 'SQLite Schema (7 Tables)' },
  { key: '/causaltrace-java/docs/UML_CLASS_DIAGRAM.md', label: 'UML Class Diagram' },
  { key: '/causaltrace-java/docs/USE_CASE_DIAGRAM.md', label: 'Use-Case Diagram' },
  { key: '/causaltrace-java/docs/DEMO_WORKFLOW.md', label: 'Demo Workflow' },
  { key: '/causaltrace-java/README.md', label: 'Maven & Eclipse README' },
];

export const ArchitectureDocsView: React.FC = () => {
  const [activeDoc, setActiveDoc] = useState(DOC_TABS[0].key);
  const content = docFiles[activeDoc] ?? 'Document not found.';

  return (
    <div className="space-y-4">
      <div>
        <h2 className="text-xl font-semibold text-slate-100">
          Architecture, Database Schema &amp; UML Specifications
        </h2>
        <p className="text-sm text-slate-400">
          Deliverable documentation stored under causaltrace-java/docs/ and causaltrace-java/README.md
        </p>
      </div>

      <div className="flex flex-wrap gap-1 rounded-xl border border-slate-800 bg-[#0F172A] p-1">
        {DOC_TABS.map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setActiveDoc(tab.key)}
            className={`rounded-lg px-3 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
              activeDoc === tab.key
                ? 'bg-blue-600 text-white'
                : 'text-slate-300 hover:bg-slate-800 hover:text-white'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      <div className="rounded-xl border border-slate-800 bg-[#111827] p-5">
        <pre className="max-h-[560px] overflow-auto whitespace-pre-wrap font-mono text-xs leading-relaxed text-slate-200">
          {content}
        </pre>
      </div>
    </div>
  );
};
