import {
  Bot,
  Cpu,
  Database,
  MessageSquare,
  Plus,
  Sparkles,
  Trash2,
  Wrench,
} from 'lucide-react';
import type { ChatSession } from '../types/agent';

export type WorkspaceTab = 'chat' | 'knowledge' | 'tools' | 'models';

interface SidebarProps {
  activeTab: WorkspaceTab;
  onSelectTab: (tab: WorkspaceTab) => void;
  sessions: ChatSession[];
  activeSessionId: number | null;
  onSelectSession: (id: number) => void;
  onNewSession: () => void;
  onDeleteSession: (id: number) => void;
}

export function Sidebar({
  activeTab,
  onSelectTab,
  sessions,
  activeSessionId,
  onSelectSession,
  onNewSession,
  onDeleteSession,
}: SidebarProps) {
  const navItems: { id: WorkspaceTab; label: string; icon: typeof MessageSquare; badge?: string }[] = [
    { id: 'chat', label: 'Agent 对话', icon: MessageSquare },
    { id: 'knowledge', label: 'RAG 知识库', icon: Database, badge: 'pgvector' },
    { id: 'tools', label: 'Tool Calling', icon: Wrench },
    { id: 'models', label: '多模型配置', icon: Cpu },
  ];

  return (
    <aside className="flex h-screen w-72 shrink-0 flex-col border-r border-slate-800/80 bg-slate-900/70 backdrop-blur-xl">
      {/* Brand */}
      <div className="flex items-center gap-3 border-b border-slate-800/80 px-5 py-4">
        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500 via-violet-500 to-cyan-500 shadow-lg shadow-indigo-500/25">
          <Bot className="h-5 w-5 text-white" />
        </div>
        <div>
          <div className="flex items-center gap-1.5">
            <h1 className="text-base font-bold tracking-tight text-white">NexusFlow Agent</h1>
            <Sparkles className="h-3.5 w-3.5 text-cyan-400" />
          </div>
          <p className="text-[11px] text-slate-400">Spring AI · pgvector · SSE</p>
        </div>
      </div>

      {/* Navigation Tabs */}
      <div className="grid grid-cols-2 gap-1.5 border-b border-slate-800/70 p-3">
        {navItems.map((item) => {
          const Icon = item.icon;
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              onClick={() => onSelectTab(item.id)}
              className={`flex items-center gap-2 rounded-lg px-2.5 py-2 text-xs font-medium transition-all ${
                active
                  ? 'bg-indigo-500/20 text-indigo-300 ring-1 ring-indigo-500/40'
                  : 'text-slate-400 hover:bg-slate-800/70 hover:text-slate-200'
              }`}
            >
              <Icon className="h-3.5 w-3.5 shrink-0" />
              <span className="truncate">{item.label}</span>
            </button>
          );
        })}
      </div>

      {/* New Session Button */}
      <div className="p-3 pb-2">
        <button
          onClick={() => {
            onSelectTab('chat');
            onNewSession();
          }}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-3 py-2.5 text-sm font-medium text-white shadow-md shadow-indigo-600/20 transition hover:bg-indigo-500 active:scale-[0.99]"
        >
          <Plus className="h-4 w-4" />
          新建多轮对话
        </button>
      </div>

      {/* Session List */}
      <div className="flex-1 overflow-y-auto px-3 py-2">
        <div className="mb-2 px-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
          历史会话 ({sessions.length})
        </div>
        {sessions.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-800 px-3 py-6 text-center text-xs text-slate-500">
            暂无会话，输入问题即可自动创建
          </div>
        ) : (
          <div className="space-y-1">
            {sessions.map((s) => {
              const selected = activeTab === 'chat' && activeSessionId === s.id;
              return (
                <div
                  key={s.id}
                  onClick={() => {
                    onSelectTab('chat');
                    onSelectSession(s.id);
                  }}
                  className={`group flex cursor-pointer items-center justify-between rounded-xl px-3 py-2.5 text-sm transition ${
                    selected
                      ? 'bg-slate-800/90 text-white ring-1 ring-slate-700'
                      : 'text-slate-400 hover:bg-slate-800/50 hover:text-slate-200'
                  }`}
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <MessageSquare className="h-4 w-4 shrink-0 text-indigo-400/80" />
                    <span className="truncate">{s.title}</span>
                  </div>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      onDeleteSession(s.id);
                    }}
                    title="删除会话"
                    className="rounded-md p-1 text-slate-500 opacity-0 transition hover:bg-rose-500/20 hover:text-rose-400 group-hover:opacity-100"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Footer Info */}
      <div className="border-t border-slate-800/80 px-4 py-3 text-[11px] text-slate-500">
        <div className="flex items-center justify-between">
          <span>PostgreSQL + pgvector</span>
          <span className="inline-flex items-center gap-1 text-emerald-400">
            <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
            HNSW 1536d
          </span>
        </div>
      </div>
    </aside>
  );
}
