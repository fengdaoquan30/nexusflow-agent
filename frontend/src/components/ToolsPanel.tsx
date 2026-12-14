import { useEffect, useState } from 'react';
import { Loader2, Play, Terminal, Wrench } from 'lucide-react';
import { api } from '../api/client';
import type { ToolDescriptor } from '../types/agent';

export function ToolsPanel() {
  const [tools, setTools] = useState<ToolDescriptor[]>([]);
  const [selected, setSelected] = useState<ToolDescriptor | null>(null);
  const [argsInput, setArgsInput] = useState('{}');
  const [running, setRunning] = useState(false);
  const [result, setResult] = useState<{ output: string; durationMs: number } | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.listTools().then((list) => {
      setTools(list);
      if (list.length > 0) {
        setSelected(list[0]);
        setArgsInput(list[0].exampleInput || '{}');
      }
    });
  }, []);

  const handleSelect = (tool: ToolDescriptor) => {
    setSelected(tool);
    setArgsInput(tool.exampleInput || '{}');
    setResult(null);
    setError(null);
  };

  const handleInvoke = async () => {
    if (!selected) return;
    setRunning(true);
    setError(null);
    try {
      const parsed = JSON.parse(argsInput) as Record<string, unknown>;
      const res = await api.invokeTool(selected.name, parsed);
      setResult({ output: res.output, durationMs: res.durationMs });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'JSON 参数格式错误或调用失败');
    } finally {
      setRunning(false);
    }
  };

  return (
    <div className="flex h-screen flex-1 flex-col overflow-hidden bg-slate-950">
      <header className="flex items-center gap-3 border-b border-slate-800/80 px-6 py-4">
        <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500/15 text-amber-400 ring-1 ring-amber-500/30">
          <Wrench className="h-5 w-5" />
        </div>
        <div>
          <h2 className="text-base font-semibold text-white">Tool Calling 工具注册中心</h2>
          <p className="text-xs text-slate-400">
            基于 Spring AI @Tool 与统一 ToolRegistry 自动注册外部扩展能力，支持在线单步调试
          </p>
        </div>
      </header>

      <div className="grid flex-1 grid-cols-12 gap-5 overflow-hidden p-6">
        {/* Left: Registered Tools */}
        <div className="col-span-5 space-y-3 overflow-y-auto pr-1">
          {tools.map((tool) => (
            <div
              key={tool.name}
              onClick={() => handleSelect(tool)}
              className={`cursor-pointer rounded-2xl border p-4 transition ${
                selected?.name === tool.name
                  ? 'border-amber-500/50 bg-amber-500/10'
                  : 'border-slate-800 bg-slate-900/60 hover:border-slate-700'
              }`}
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="font-mono text-sm font-semibold text-white">{tool.name}</span>
                  <span className="text-xs text-slate-400">({tool.displayName})</span>
                </div>
                <span className="rounded-full bg-slate-800 px-2.5 py-0.5 text-[10px] font-semibold tracking-wider text-amber-300">
                  {tool.category}
                </span>
              </div>
              <p className="mt-2 text-xs leading-relaxed text-slate-400">{tool.description}</p>
            </div>
          ))}
        </div>

        {/* Right: Tool Execution Workbench */}
        <div className="col-span-7 flex flex-col overflow-hidden rounded-2xl border border-slate-800/80 bg-slate-900/50">
          {selected ? (
            <>
              <div className="flex items-center justify-between border-b border-slate-800/80 px-5 py-3.5">
                <div className="flex items-center gap-2">
                  <Terminal className="h-4 w-4 text-amber-400" />
                  <span className="text-sm font-semibold text-white">调试工具：{selected.name}</span>
                </div>
                <button
                  onClick={handleInvoke}
                  disabled={running}
                  className="flex items-center gap-1.5 rounded-xl bg-amber-500 px-4 py-1.5 text-xs font-semibold text-slate-950 transition hover:bg-amber-400 disabled:opacity-50"
                >
                  {running ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Play className="h-3.5 w-3.5" />}
                  执行调用
                </button>
              </div>
              <div className="flex-1 space-y-4 overflow-y-auto p-5">
                <div>
                  <div className="mb-1.5 text-xs font-medium text-slate-400">JSON Schema 参数定义</div>
                  <pre className="rounded-xl border border-slate-800 bg-slate-950 p-3 font-mono text-[11px] text-slate-400">
                    {JSON.stringify(selected.parametersSchema, null, 2)}
                  </pre>
                </div>

                <div>
                  <div className="mb-1.5 text-xs font-medium text-slate-300">请求入参 (JSON)</div>
                  <textarea
                    value={argsInput}
                    onChange={(e) => setArgsInput(e.target.value)}
                    rows={4}
                    className="w-full rounded-xl border border-slate-700 bg-slate-950 p-3 font-mono text-xs text-indigo-200 outline-none focus:border-amber-500"
                  />
                </div>

                {error && (
                  <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3 text-xs text-rose-300">
                    {error}
                  </div>
                )}

                {result && (
                  <div>
                    <div className="mb-1.5 flex items-center justify-between text-xs">
                      <span className="font-medium text-emerald-400">返回结果</span>
                      <span className="font-mono text-slate-500">耗时 {result.durationMs} ms</span>
                    </div>
                    <pre className="whitespace-pre-wrap rounded-xl border border-emerald-500/30 bg-emerald-500/5 p-3.5 font-mono text-xs leading-relaxed text-emerald-200">
                      {result.output}
                    </pre>
                  </div>
                )}
              </div>
            </>
          ) : (
            <div className="flex flex-1 items-center justify-center text-xs text-slate-500">
              正在加载注册工具...
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
