import { useEffect, useRef, useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import {
  Activity,
  Bot,
  CheckCircle2,
  ChevronDown,
  ChevronRight,
  Clock,
  Database,
  History,
  Loader2,
  Send,
  Sparkles,
  Square,
  User,
  Wrench,
} from 'lucide-react';
import { api } from '../api/client';
import type {
  AgentEvent,
  AgentPlanStep,
  AgentStepRecord,
  ChatMessage,
  LiveTraceState,
  ModelProviderConfig,
  RagHit,
  SearchMode,
} from '../types/agent';

interface ChatWorkspaceProps {
  sessionId: number | null;
  onSessionCreated: (id: number) => void;
  onConversationUpdated: () => void;
  models: ModelProviderConfig[];
  selectedModelId?: number;
  onSelectModelId: (id: number) => void;
}

const DEMO_PROMPTS = [
  {
    title: 'RAG 架构深度问答',
    desc: '触发 pgvector 向量检索 + 引用溯源',
    query: 'NexusFlow Agent 的状态机和 pgvector RAG 检索流程是如何设计的？',
  },
  {
    title: '多工具协同调用',
    desc: '自动规划调用 calculator + datetime_tool',
    query: '帮我计算 (1280 * 0.85) + 320 / 4，并告诉我今天是几号以及 7 天后的日期',
  },
  {
    title: '网页探测 + 知识库融合',
    desc: '调用 http_inspect 工具并结合知识库回答',
    query: '请探测 https://spring.io 的状态码，并结合知识库说明多模型是如何接入的',
  },
];

const STATE_META: Record<string, { label: string; color: string }> = {
  IDLE: { label: '就绪', color: 'bg-slate-700 text-slate-300' },
  PLANNING: { label: 'PLANNING · 任务规划中', color: 'bg-indigo-500/20 text-indigo-300 ring-1 ring-indigo-500/40' },
  EXECUTING: { label: 'EXECUTING · 执行工具/检索', color: 'bg-amber-500/20 text-amber-300 ring-1 ring-amber-500/40' },
  OBSERVING: { label: 'OBSERVING · 观察校验', color: 'bg-cyan-500/20 text-cyan-300 ring-1 ring-cyan-500/40' },
  SYNTHESIZING: { label: 'SYNTHESIZING · 流式生成', color: 'bg-violet-500/20 text-violet-300 ring-1 ring-violet-500/40' },
  COMPLETED: { label: 'COMPLETED · 已完成', color: 'bg-emerald-500/20 text-emerald-300 ring-1 ring-emerald-500/40' },
  FAILED: { label: 'FAILED · 执行失败', color: 'bg-rose-500/20 text-rose-300 ring-1 ring-rose-500/40' },
};

export function ChatWorkspace({
  sessionId,
  onSessionCreated,
  onConversationUpdated,
  models,
  selectedModelId,
  onSelectModelId,
}: ChatWorkspaceProps) {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [enableRag, setEnableRag] = useState(true);
  const [searchMode, setSearchMode] = useState<SearchMode>('HYBRID');
  const [enableTools, setEnableTools] = useState(true);
  const [streaming, setStreaming] = useState(false);
  const [streamingText, setStreamingText] = useState('');
  const [liveTrace, setLiveTrace] = useState<LiveTraceState | null>(null);
  const [traceExpanded, setTraceExpanded] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Persisted execution steps drawer/inline viewer
  const [expandedExecSteps, setExpandedExecSteps] = useState<Record<number, AgentStepRecord[]>>({});

  const abortRef = useRef<AbortController | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (sessionId == null) {
      setMessages([]);
      setLiveTrace(null);
      setStreamingText('');
      return;
    }
    api.getSessionMessages(sessionId).then(setMessages).catch(() => {});
  }, [sessionId]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, streamingText, liveTrace]);

  const toggleHistoryTrace = async (executionId: number) => {
    if (expandedExecSteps[executionId]) {
      setExpandedExecSteps((prev) => {
        const next = { ...prev };
        delete next[executionId];
        return next;
      });
      return;
    }
    try {
      const detail = await api.getExecutionDetail(executionId);
      setExpandedExecSteps((prev) => ({ ...prev, [executionId]: detail.steps || [] }));
    } catch {
      // ignore
    }
  };

  const handleStop = () => {
    abortRef.current?.abort();
    setStreaming(false);
  };

  const handleSend = async (overrideQuery?: string) => {
    const query = (overrideQuery ?? input).trim();
    if (!query || streaming) return;

    setInput('');
    setError(null);
    setStreaming(true);
    setStreamingText('');
    setTraceExpanded(true);

    const optimisticUserMsg: ChatMessage = {
      id: Date.now(),
      sessionId: sessionId ?? 0,
      role: 'USER',
      content: query,
      createdAt: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, optimisticUserMsg]);

    const trace: LiveTraceState = {
      state: 'PLANNING',
      plan: [],
      ragHits: [],
      tools: [],
      thoughts: [],
    };
    setLiveTrace({ ...trace });

    const controller = new AbortController();
    abortRef.current = controller;
    let resolvedSessionId = sessionId;

    try {
      await api.streamAgentChat(
        {
          sessionId: sessionId ?? undefined,
          query,
          modelConfigId: selectedModelId,
          enableRag,
          enableTools,
          topK: 4,
          searchMode,
        },
        (evt: AgentEvent) => {
          if (evt.type === 'session' && evt.sessionId) {
            resolvedSessionId = evt.sessionId;
            if (sessionId == null) {
              onSessionCreated(evt.sessionId);
            }
            if (evt.meta) {
              trace.modelName = String(evt.meta.modelName ?? '');
              trace.demoMode = Boolean(evt.meta.demoMode);
              setLiveTrace({ ...trace });
            }
          } else if (evt.type === 'state' && evt.state) {
            trace.state = evt.state;
            setLiveTrace({ ...trace });
          } else if (evt.type === 'plan' && Array.isArray(evt.data)) {
            trace.plan = evt.data as AgentPlanStep[];
            setLiveTrace({ ...trace });
          } else if (evt.type === 'rag_hits' && Array.isArray(evt.data)) {
            trace.ragHits = evt.data as RagHit[];
            setLiveTrace({ ...trace });
          } else if (evt.type === 'tool_call') {
            trace.tools = [
              ...trace.tools,
              {
                stepIndex: evt.stepIndex ?? trace.tools.length + 1,
                toolName: evt.toolName ?? 'tool',
                title: evt.title ?? '工具调用',
                args: evt.data,
                status: 'running',
              },
            ];
            setLiveTrace({ ...trace });
          } else if (evt.type === 'tool_result') {
            trace.tools = trace.tools.map((t) =>
              t.stepIndex === evt.stepIndex
                ? { ...t, output: evt.content, durationMs: evt.durationMs, status: 'done' }
                : t
            );
            setLiveTrace({ ...trace });
          } else if (evt.type === 'thought' && evt.content) {
            trace.thoughts = [...trace.thoughts, evt.content];
            setLiveTrace({ ...trace });
          } else if (evt.type === 'token' && evt.content) {
            setStreamingText((prev) => prev + evt.content);
          } else if (evt.type === 'done') {
            trace.state = 'COMPLETED';
            trace.durationMs = evt.durationMs;
            setLiveTrace({ ...trace });
          } else if (evt.type === 'error') {
            trace.state = 'FAILED';
            setLiveTrace({ ...trace });
            setError(evt.content || 'Agent 执行出错');
          }
        },
        controller.signal
      );

      if (resolvedSessionId != null) {
        const persisted = await api.getSessionMessages(resolvedSessionId);
        setMessages(persisted);
        onConversationUpdated();
      }
      setStreamingText('');
    } catch (err) {
      if ((err as Error).name !== 'AbortError') {
        setError(err instanceof Error ? err.message : '流式请求失败');
      }
    } finally {
      setStreaming(false);
      abortRef.current = null;
    }
  };

  const currentBadge = STATE_META[liveTrace?.state ?? 'IDLE'] ?? STATE_META.IDLE;

  return (
    <main className="flex h-screen flex-1 flex-col overflow-hidden bg-slate-950">
      {/* Top Toolbar */}
      <header className="flex items-center justify-between border-b border-slate-800/80 bg-slate-900/40 px-6 py-3 backdrop-blur">
        <div className="flex items-center gap-3">
          <select
            value={selectedModelId ?? ''}
            onChange={(e) => onSelectModelId(Number(e.target.value))}
            className="rounded-xl border border-slate-700/80 bg-slate-900 px-3 py-1.5 text-xs font-medium text-slate-200 outline-none focus:border-indigo-500"
          >
            {models.map((m) => (
              <option key={m.id} value={m.id}>
                {m.name} ({m.chatModel})
              </option>
            ))}
          </select>

          <button
            onClick={() => setEnableRag((v) => !v)}
            className={`flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium transition ${
              enableRag
                ? 'border-cyan-500/40 bg-cyan-500/15 text-cyan-300'
                : 'border-slate-700 bg-slate-900 text-slate-500'
            }`}
          >
            <Database className="h-3.5 w-3.5" />
            RAG {enableRag ? 'ON' : 'OFF'}
          </button>

          {enableRag && (
            <select
              value={searchMode}
              onChange={(e) => setSearchMode(e.target.value as SearchMode)}
              title="选择 RAG 检索策略"
              className="rounded-xl border border-cyan-500/30 bg-slate-900 px-2.5 py-1.5 text-xs font-medium text-cyan-200 outline-none focus:border-cyan-400"
            >
              <option value="HYBRID">混合检索 (RRF)</option>
              <option value="VECTOR">纯向量 (pgvector)</option>
              <option value="KEYWORD">纯关键词</option>
            </select>
          )}

          <button
            onClick={() => setEnableTools((v) => !v)}
            className={`flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-medium transition ${
              enableTools
                ? 'border-amber-500/40 bg-amber-500/15 text-amber-300'
                : 'border-slate-700 bg-slate-900 text-slate-500'
            }`}
          >
            <Wrench className="h-3.5 w-3.5" />
            Tool Calling {enableTools ? 'ON' : 'OFF'}
          </button>
        </div>

        <div className={`flex items-center gap-1.5 rounded-full px-3 py-1 text-[11px] font-medium ${currentBadge.color}`}>
          <Activity className={`h-3.5 w-3.5 ${streaming ? 'animate-pulse' : ''}`} />
          <span>{currentBadge.label}</span>
        </div>
      </header>

      {/* Message Stream */}
      <div className="flex-1 overflow-y-auto px-6 py-6">
        <div className="mx-auto max-w-4xl space-y-6">
          {messages.length === 0 && !streaming && (
            <div className="mt-10 text-center">
              <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-br from-indigo-500 via-violet-500 to-cyan-500 shadow-xl shadow-indigo-500/20">
                <Sparkles className="h-7 w-7 text-white" />
              </div>
              <h2 className="text-2xl font-bold tracking-tight text-white">NexusFlow Agent 智能编排平台</h2>
              <p className="mx-auto mt-2 max-w-xl text-sm text-slate-400">
                基于 Spring Boot + Spring AI + PostgreSQL/pgvector + MyBatis + React SSE 打造，
                完整可视化展示任务规划、外部工具调用与向量知识检索闭环。
              </p>

              <div className="mt-8 grid grid-cols-1 gap-3 text-left md:grid-cols-3">
                {DEMO_PROMPTS.map((item) => (
                  <button
                    key={item.title}
                    onClick={() => handleSend(item.query)}
                    className="group rounded-2xl border border-slate-800 bg-slate-900/60 p-4 transition hover:border-indigo-500/50 hover:bg-slate-900"
                  >
                    <div className="text-sm font-semibold text-white group-hover:text-indigo-300">
                      {item.title}
                    </div>
                    <div className="mt-1 text-[11px] text-cyan-400/90">{item.desc}</div>
                    <div className="mt-2.5 line-clamp-2 text-xs text-slate-400">{item.query}</div>
                  </button>
                ))}
              </div>
            </div>
          )}

          {messages.map((msg) => {
            const isUser = msg.role === 'USER';
            let meta: { modelName?: string; durationMs?: number; ragHits?: RagHit[] } | null = null;
            if (!isUser && msg.metadataJson) {
              try {
                meta = JSON.parse(msg.metadataJson);
              } catch {
                meta = null;
              }
            }
            const steps = msg.executionId ? expandedExecSteps[msg.executionId] : undefined;

            return (
              <div key={msg.id} className={`flex gap-3.5 ${isUser ? 'justify-end' : 'justify-start'}`}>
                {!isUser && (
                  <div className="mt-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-indigo-500/20 text-indigo-300 ring-1 ring-indigo-500/40">
                    <Bot className="h-4 w-4" />
                  </div>
                )}

                <div className={`max-w-[85%] ${isUser ? 'order-1' : ''}`}>
                  <div
                    className={`rounded-2xl px-4 py-3 text-sm ${
                      isUser
                        ? 'bg-indigo-600 text-white shadow-md shadow-indigo-600/20'
                        : 'border border-slate-800/90 bg-slate-900/75 text-slate-200'
                    }`}
                  >
                    {isUser ? (
                      <p className="whitespace-pre-wrap leading-relaxed">{msg.content}</p>
                    ) : (
                      <div className="markdown-body">
                        <ReactMarkdown remarkPlugins={[remarkGfm]}>{msg.content}</ReactMarkdown>
                      </div>
                    )}
                  </div>

                  {!isUser && (
                    <div className="mt-1.5 flex flex-wrap items-center gap-3 px-1 text-[11px] text-slate-500">
                      {meta?.modelName && <span>模型: {meta.modelName}</span>}
                      {meta?.durationMs != null && (
                        <span className="inline-flex items-center gap-1">
                          <Clock className="h-3 w-3" /> {meta.durationMs} ms
                        </span>
                      )}
                      {meta?.ragHits && meta.ragHits.length > 0 && (
                        <span className="text-cyan-400">RAG 引用 {meta.ragHits.length} 条</span>
                      )}
                      {msg.executionId && (
                        <button
                          onClick={() => toggleHistoryTrace(msg.executionId!)}
                          className="inline-flex items-center gap-1 text-indigo-400 hover:text-indigo-300"
                        >
                          <History className="h-3 w-3" />
                          {steps ? '收起执行轨迹' : '查看 Agent 执行轨迹'}
                        </button>
                      )}
                    </div>
                  )}

                  {steps && (
                    <div className="mt-2 space-y-2 rounded-xl border border-slate-800 bg-slate-900/90 p-3 text-xs">
                      <div className="font-semibold text-indigo-300">
                        Agent 全链路审计轨迹 (Execution #{msg.executionId})
                      </div>
                      {steps.map((st) => (
                        <div
                          key={st.id}
                          className="rounded-lg border border-slate-800/80 bg-slate-950/70 px-3 py-2"
                        >
                          <div className="flex items-center justify-between text-[11px]">
                            <span className="font-medium text-slate-200">
                              #{st.stepIndex} [{st.stepType}] {st.title}
                            </span>
                            <span className="font-mono text-slate-500">{st.durationMs} ms</span>
                          </div>
                          {st.toolName && (
                            <div className="mt-1 font-mono text-[11px] text-amber-300">
                              Tool: {st.toolName} · Input: {st.inputPayload}
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                {isUser && (
                  <div className="order-2 mt-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-slate-800 text-slate-300">
                    <User className="h-4 w-4" />
                  </div>
                )}
              </div>
            );
          })}

          {/* Live Streaming Assistant & Agent Trace */}
          {streaming && liveTrace && (
            <div className="flex gap-3.5">
              <div className="mt-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-indigo-500/20 text-indigo-300 ring-1 ring-indigo-500/40">
                <Loader2 className="h-4 w-4 animate-spin" />
              </div>
              <div className="w-full max-w-[85%] space-y-3">
                {/* Collapsible Agent Execution Panel */}
                <div className="overflow-hidden rounded-2xl border border-indigo-500/30 bg-slate-900/80">
                  <button
                    onClick={() => setTraceExpanded((v) => !v)}
                    className="flex w-full items-center justify-between px-4 py-2.5 text-xs font-medium text-indigo-300 hover:bg-slate-800/60"
                  >
                    <span className="flex items-center gap-2">
                      {traceExpanded ? <ChevronDown className="h-4 w-4" /> : <ChevronRight className="h-4 w-4" />}
                      Agent 实时思考与执行链路（{liveTrace.state}）
                    </span>
                    <span className="font-mono text-[11px] text-slate-400">
                      Plan {liveTrace.plan.length} · RAG {liveTrace.ragHits.length} · Tools {liveTrace.tools.length}
                    </span>
                  </button>

                  {traceExpanded && (
                    <div className="space-y-3 border-t border-slate-800/80 p-4 text-xs">
                      {/* Plan */}
                      {liveTrace.plan.length > 0 && (
                        <div>
                          <div className="mb-1.5 font-semibold text-slate-300">1. 任务规划 (Task Plan)</div>
                          <div className="space-y-1">
                            {liveTrace.plan.map((p) => (
                              <div key={p.stepNo} className="flex items-center gap-2 text-slate-400">
                                <span className="flex h-4 w-4 shrink-0 items-center justify-center rounded-full bg-indigo-500/20 font-mono text-[10px] text-indigo-300">
                                  {p.stepNo}
                                </span>
                                <span className="rounded bg-slate-800 px-1.5 py-0.5 font-mono text-[10px] text-cyan-300">
                                  {p.actionType}
                                </span>
                                <span>{p.goal}</span>
                              </div>
                            ))}
                          </div>
                        </div>
                      )}

                      {/* RAG Hits */}
                      {liveTrace.ragHits.length > 0 && (
                        <div>
                          <div className="mb-1.5 font-semibold text-cyan-300">
                            2. RAG 知识库命中 ({liveTrace.ragHits.length} 条 · {searchMode})
                          </div>
                          <div className="grid grid-cols-1 gap-2 md:grid-cols-2">
                            {liveTrace.ragHits.map((h) => (
                              <div
                                key={h.chunkId}
                                className="rounded-xl border border-cyan-500/20 bg-cyan-500/5 p-2.5 text-[11px]"
                              >
                                <div className="flex items-center justify-between gap-1 text-cyan-300">
                                  <span className="truncate font-medium">
                                    {h.filename} #{h.chunkIndex + 1}
                                  </span>
                                  <div className="flex shrink-0 items-center gap-1 font-mono">
                                    {h.matchSource && (
                                      <span className="rounded bg-cyan-500/20 px-1 text-[10px]">
                                        {h.matchSource}
                                      </span>
                                    )}
                                    <span>{(h.similarity * 100).toFixed(1)}%</span>
                                  </div>
                                </div>
                                <p className="mt-1 line-clamp-2 text-slate-400">{h.content}</p>
                              </div>
                            ))}
                          </div>
                        </div>
                      )}

                      {/* Tool Calls */}
                      {liveTrace.tools.length > 0 && (
                        <div>
                          <div className="mb-1.5 font-semibold text-amber-300">
                            3. Tool Calling 外部工具执行
                          </div>
                          <div className="space-y-2">
                            {liveTrace.tools.map((t) => (
                              <div
                                key={t.stepIndex}
                                className="rounded-xl border border-amber-500/25 bg-amber-500/5 p-2.5 text-[11px]"
                              >
                                <div className="flex items-center justify-between">
                                  <span className="font-mono font-semibold text-amber-300">{t.toolName}</span>
                                  {t.status === 'running' ? (
                                    <Loader2 className="h-3.5 w-3.5 animate-spin text-amber-400" />
                                  ) : (
                                    <span className="inline-flex items-center gap-1 text-emerald-400">
                                      <CheckCircle2 className="h-3 w-3" /> {t.durationMs} ms
                                    </span>
                                  )}
                                </div>
                                {t.args != null && (
                                  <div className="mt-1 font-mono text-slate-400">
                                    入参: {JSON.stringify(t.args)}
                                  </div>
                                )}
                                {t.output && (
                                  <div className="mt-1 whitespace-pre-wrap text-slate-200">{t.output}</div>
                                )}
                              </div>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>
                  )}
                </div>

                {/* Streaming Answer Bubble */}
                {streamingText && (
                  <div className="rounded-2xl border border-slate-800/90 bg-slate-900/75 px-4 py-3 text-sm text-slate-200">
                    <div className="markdown-body">
                      <ReactMarkdown remarkPlugins={[remarkGfm]}>{streamingText}</ReactMarkdown>
                    </div>
                  </div>
                )}
              </div>
            </div>
          )}

          {error && (
            <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-3 text-xs text-rose-300">
              {error}
            </div>
          )}

          <div ref={bottomRef} />
        </div>
      </div>

      {/* Input Dock */}
      <div className="border-t border-slate-800/80 bg-slate-900/50 px-6 py-4 backdrop-blur">
        <div className="mx-auto flex max-w-4xl items-end gap-3 rounded-2xl border border-slate-700/80 bg-slate-950/90 p-2.5 shadow-lg focus-within:border-indigo-500/70">
          <textarea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                handleSend();
              }
            }}
            rows={2}
            placeholder="输入你的任务或问题（支持多轮对话、RAG 知识库问答、公式计算、时间推算、URL 探测）... Enter 发送，Shift+Enter 换行"
            className="max-h-36 flex-1 resize-none bg-transparent px-2 py-1 text-sm text-slate-100 placeholder-slate-500 outline-none"
          />
          {streaming ? (
            <button
              onClick={handleStop}
              className="flex h-10 items-center gap-1.5 rounded-xl bg-rose-600 px-4 text-xs font-semibold text-white transition hover:bg-rose-500"
            >
              <Square className="h-3.5 w-3.5 fill-current" />
              停止
            </button>
          ) : (
            <button
              onClick={() => handleSend()}
              disabled={!input.trim()}
              className="flex h-10 items-center gap-1.5 rounded-xl bg-indigo-600 px-4 text-xs font-semibold text-white shadow-md shadow-indigo-600/25 transition hover:bg-indigo-500 disabled:opacity-40"
            >
              <Send className="h-3.5 w-3.5" />
              发送
            </button>
          )}
        </div>
      </div>
    </main>
  );
}
