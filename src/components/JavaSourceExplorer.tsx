import React, { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Search } from 'lucide-react';

const rawFiles = import.meta.glob('/causaltrace-java/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

export const JavaSourceExplorer: React.FC = () => {
  const filePaths = useMemo(() => Object.keys(rawFiles).sort(), []);
  const [selectedPath, setSelectedPath] = useState<string>(
    filePaths.find((p) => p.endsWith('/Main.java')) ?? filePaths[0] ?? ''
  );
  const [filterText, setFilterText] = useState('');
  const [copied, setCopied] = useState(false);

  const filteredPaths = useMemo(() => {
    const q = filterText.trim().toLowerCase();
    if (!q) return filePaths;
    return filePaths.filter((p) => p.toLowerCase().includes(q));
  }, [filePaths, filterText]);

  const activeContent = selectedPath ? rawFiles[selectedPath] ?? '' : '';

  const handleCopy = async () => {
    if (!activeContent) return;
    await navigator.clipboard.writeText(activeContent);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const handleDownloadFile = () => {
    if (!selectedPath) return;
    const filename = selectedPath.split('/').pop() ?? 'source.txt';
    const blob = new Blob([activeContent], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleDownloadBundle = () => {
    const bundle = filePaths.map((p) => ({
      path: p.replace(/^\//, ''),
      content: rawFiles[p],
    }));
    const blob = new Blob([JSON.stringify({ project: 'causaltrace-java', files: bundle }, null, 2)], {
      type: 'application/json;charset=utf-8',
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'causaltrace-java-project-bundle.json';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-100">
            Java 17 Maven &amp; Swing Source Repository
          </h2>
          <p className="text-sm text-slate-400">
            {filePaths.length} project files under causaltrace-java/ · Complete Java Swing GUI, SQLite JDBC DAOs, Graph Algorithms, and JUnit 5 tests
          </p>
        </div>
        <button
          type="button"
          onClick={handleDownloadBundle}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-xs font-medium text-white hover:bg-blue-500 transition-colors whitespace-nowrap shrink-0"
        >
          <Download className="h-3.5 w-3.5" />
          Export Full Java Bundle (.json)
        </button>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        <div className="lg:col-span-4 rounded-xl border border-slate-800 bg-[#111827] p-3">
          <label className="sr-only" htmlFor="java-file-search">
            Filter Java project files
          </label>
          <div className="relative mb-3">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-400" />
            <input
              id="java-file-search"
              type="text"
              value={filterText}
              onChange={(e) => setFilterText(e.target.value)}
              placeholder="Filter files (e.g. DatabaseManager, Test)..."
              className="w-full rounded-lg border border-slate-700 bg-[#0B1120] py-1.5 pl-8 pr-3 text-xs text-slate-100 placeholder:text-slate-500 focus:border-cyan-500 focus:outline-none"
            />
          </div>

          <div className="max-h-[540px] space-y-1 overflow-y-auto pr-1">
            {filteredPaths.map((path) => {
              const short = path.replace('/causaltrace-java/', '');
              const active = path === selectedPath;
              return (
                <button
                  key={path}
                  type="button"
                  onClick={() => setSelectedPath(path)}
                  className={`flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-left font-mono text-xs transition-colors ${
                    active
                      ? 'bg-blue-600/20 text-cyan-300 border border-blue-500/40'
                      : 'text-slate-300 hover:bg-slate-800/70'
                  }`}
                >
                  <FileCode2 className="h-3.5 w-3.5 shrink-0 text-slate-400" />
                  <span className="truncate">{short}</span>
                </button>
              );
            })}
          </div>
        </div>

        <div className="lg:col-span-8 rounded-xl border border-slate-800 bg-[#111827] overflow-hidden">
          <div className="flex items-center justify-between gap-2 border-b border-slate-800 bg-[#0F172A] px-4 py-2.5">
            <span className="truncate font-mono text-xs text-cyan-300">
              {selectedPath.replace(/^\//, '')}
            </span>
            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={handleCopy}
                className="inline-flex items-center gap-1.5 rounded-md border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap shrink-0"
              >
                {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
              <button
                type="button"
                onClick={handleDownloadFile}
                className="inline-flex items-center gap-1.5 rounded-md border border-slate-700 bg-slate-800 px-2.5 py-1 text-xs text-slate-200 hover:bg-slate-700 whitespace-nowrap shrink-0"
              >
                <Download className="h-3.5 w-3.5" />
                Save File
              </button>
            </div>
          </div>

          <pre className="max-h-[540px] overflow-auto p-4 font-mono text-xs leading-relaxed text-slate-200">
            <code>{activeContent}</code>
          </pre>
        </div>
      </div>
    </div>
  );
};
