import { useEffect, useState } from 'react';
import { CheckCircle2, Cpu, Plus, Save, Star, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import type { ModelProviderConfig } from '../types/agent';

interface ModelsPanelProps {
  onModelsChanged: () => void;
}

const EMPTY_FORM: Partial<ModelProviderConfig> = {
  name: '',
  provider: 'OPENAI_COMPATIBLE',
  baseUrl: 'https://api.deepseek.com',
  apiKey: '',
  chatModel: 'deepseek-chat',
  embeddingModel: '',
  temperature: 0.3,
  maxTokens: 4096,
  isDefault: false,
  demoMode: false,
  enabled: true,
};

export function ModelsPanel({ onModelsChanged }: ModelsPanelProps) {
  const [models, setModels] = useState<ModelProviderConfig[]>([]);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<Partial<ModelProviderConfig>>(EMPTY_FORM);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    const list = await api.listModels();
    setModels(list);
  };

  useEffect(() => {
    load();
  }, []);

  const startEdit = (m: ModelProviderConfig) => {
    setEditingId(m.id);
    setForm({ ...m, apiKey: '' });
    setNotice(null);
    setError(null);
  };

  const startNew = () => {
    setEditingId(null);
    setForm({ ...EMPTY_FORM });
    setNotice(null);
    setError(null);
  };

  const handleSave = async () => {
    if (!form.name || !form.baseUrl || !form.chatModel) {
      setError('请完整填写配置名称、Base URL 和对话模型名称');
      return;
    }
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      if (editingId != null) {
        await api.updateModel(editingId, form);
        setNotice('模型配置已更新');
      } else {
        await api.createModel(form);
        setNotice('已新增模型配置');
      }
      await load();
      onModelsChanged();
    } catch (err) {
      setError(err instanceof Error ? err.message : '保存失败');
    } finally {
      setSaving(false);
    }
  };

  const handleSetDefault = async (id: number) => {
    await api.setDefaultModel(id);
    await load();
    onModelsChanged();
    setNotice('默认模型已切换');
  };

  const handleDelete = async (id: number) => {
    await api.deleteModel(id);
    if (editingId === id) startNew();
    await load();
    onModelsChanged();
  };

  return (
    <div className="flex h-screen flex-1 flex-col overflow-hidden bg-slate-950">
      <header className="flex items-center justify-between border-b border-slate-800/80 px-6 py-4">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-violet-500/15 text-violet-400 ring-1 ring-violet-500/30">
            <Cpu className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-semibold text-white">多模型接入与路由管理</h2>
            <p className="text-xs text-slate-400">
              基于 Spring AI OpenAI 兼容协议动态路由，支持 DeepSeek / 通义千问 / OpenAI / 中转站热切换
            </p>
          </div>
        </div>
        <button
          onClick={startNew}
          className="flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-indigo-500"
        >
          <Plus className="h-4 w-4" />
          新增自定义模型
        </button>
      </header>

      <div className="grid flex-1 grid-cols-12 gap-5 overflow-hidden p-6">
        {/* Left list */}
        <div className="col-span-6 space-y-3 overflow-y-auto pr-1">
          {models.map((m) => (
            <div
              key={m.id}
              onClick={() => startEdit(m)}
              className={`cursor-pointer rounded-2xl border p-4 transition ${
                editingId === m.id
                  ? 'border-violet-500/60 bg-violet-500/10'
                  : 'border-slate-800 bg-slate-900/60 hover:border-slate-700'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="text-sm font-semibold text-white">{m.name}</span>
                  {m.isDefault && (
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/20 px-2 py-0.5 text-[10px] font-medium text-emerald-300">
                      <CheckCircle2 className="h-3 w-3" />
                      默认
                    </span>
                  )}
                  {m.demoMode && (
                    <span className="rounded-full bg-cyan-500/20 px-2 py-0.5 text-[10px] font-medium text-cyan-300">
                      免 Key 演示
                    </span>
                  )}
                </div>
                <div className="flex items-center gap-1">
                  {!m.isDefault && (
                    <button
                      onClick={(e) => {
                        e.stopPropagation();
                        handleSetDefault(m.id);
                      }}
                      title="设为默认模型"
                      className="rounded-lg p-1.5 text-slate-400 hover:bg-emerald-500/20 hover:text-emerald-300"
                    >
                      <Star className="h-3.5 w-3.5" />
                    </button>
                  )}
                  {!m.demoMode && (
                    <button
                      onClick={(e) => {
                        e.stopPropagation();
                        handleDelete(m.id);
                      }}
                      title="删除配置"
                      className="rounded-lg p-1.5 text-slate-400 hover:bg-rose-500/20 hover:text-rose-400"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              </div>
              <div className="mt-2.5 grid grid-cols-2 gap-y-1 text-xs text-slate-400">
                <div>厂商：<span className="text-slate-200">{m.provider}</span></div>
                <div>模型：<span className="font-mono text-indigo-300">{m.chatModel}</span></div>
                <div className="col-span-2 truncate">
                  Base URL：<span className="font-mono text-slate-300">{m.baseUrl}</span>
                </div>
                <div>
                  API Key：<span className="font-mono text-slate-300">{m.apiKey || '未配置'}</span>
                </div>
                <div>
                  Embedding：<span className="font-mono text-slate-300">{m.embeddingModel || 'local-semantic-1536'}</span>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* Right Editor */}
        <div className="col-span-6 flex flex-col overflow-y-auto rounded-2xl border border-slate-800/80 bg-slate-900/50 p-5">
          <h3 className="mb-4 text-sm font-semibold text-white">
            {editingId != null ? `编辑模型配置 #${editingId}` : '新增 OpenAI 兼容模型'}
          </h3>

          {notice && (
            <div className="mb-3 rounded-xl border border-emerald-500/40 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-300">
              {notice}
            </div>
          )}
          {error && (
            <div className="mb-3 rounded-xl border border-rose-500/40 bg-rose-500/10 px-3 py-2 text-xs text-rose-300">
              {error}
            </div>
          )}

          <div className="space-y-3.5 text-xs">
            <div>
              <label className="mb-1 block text-slate-400">配置名称</label>
              <input
                value={form.name || ''}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                placeholder="例如：DeepSeek-V3 / 我的中转站"
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-slate-100 outline-none focus:border-indigo-500"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="mb-1 block text-slate-400">Provider 标识</label>
                <input
                  value={form.provider || ''}
                  onChange={(e) => setForm({ ...form, provider: e.target.value })}
                  placeholder="DEEPSEEK / OPENAI / DASHSCOPE"
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-slate-100 outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="mb-1 block text-slate-400">对话模型名称 (Chat Model)</label>
                <input
                  value={form.chatModel || ''}
                  onChange={(e) => setForm({ ...form, chatModel: e.target.value })}
                  placeholder="deepseek-chat / gpt-4o-mini / qwen-plus"
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-slate-100 outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            <div>
              <label className="mb-1 block text-slate-400">API Base URL（无需末尾 /v1）</label>
              <input
                value={form.baseUrl || ''}
                onChange={(e) => setForm({ ...form, baseUrl: e.target.value })}
                placeholder="https://api.deepseek.com"
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-slate-100 outline-none focus:border-indigo-500"
              />
            </div>

            <div>
              <label className="mb-1 block text-slate-400">
                API Key {editingId != null && <span className="text-slate-500">(留空表示保留原密钥)</span>}
              </label>
              <input
                type="password"
                value={form.apiKey || ''}
                onChange={(e) => setForm({ ...form, apiKey: e.target.value })}
                placeholder="sk-..."
                className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-slate-100 outline-none focus:border-indigo-500"
              />
            </div>

            <div className="grid grid-cols-3 gap-3">
              <div>
                <label className="mb-1 block text-slate-400">Embedding 模型（可选）</label>
                <input
                  value={form.embeddingModel || ''}
                  onChange={(e) => setForm({ ...form, embeddingModel: e.target.value })}
                  placeholder="留空走本地 1536d"
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 font-mono text-slate-100 outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="mb-1 block text-slate-400">Temperature</label>
                <input
                  type="number"
                  step="0.1"
                  min="0"
                  max="2"
                  value={form.temperature ?? 0.3}
                  onChange={(e) => setForm({ ...form, temperature: Number(e.target.value) })}
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-slate-100 outline-none focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="mb-1 block text-slate-400">Max Tokens</label>
                <input
                  type="number"
                  value={form.maxTokens ?? 4096}
                  onChange={(e) => setForm({ ...form, maxTokens: Number(e.target.value) })}
                  className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-slate-100 outline-none focus:border-indigo-500"
                />
              </div>
            </div>

            <div className="flex items-center gap-6 pt-1">
              <label className="flex items-center gap-2 text-slate-300">
                <input
                  type="checkbox"
                  checked={Boolean(form.isDefault)}
                  onChange={(e) => setForm({ ...form, isDefault: e.target.checked })}
                  className="rounded border-slate-600 bg-slate-950 text-indigo-500"
                />
                设为默认模型
              </label>
              <label className="flex items-center gap-2 text-slate-300">
                <input
                  type="checkbox"
                  checked={Boolean(form.demoMode)}
                  onChange={(e) => setForm({ ...form, demoMode: e.target.checked })}
                  className="rounded border-slate-600 bg-slate-950 text-cyan-500"
                />
                启用免 Key 本地演示模式
              </label>
            </div>

            <div className="pt-2">
              <button
                onClick={handleSave}
                disabled={saving}
                className="flex items-center gap-2 rounded-xl bg-violet-600 px-5 py-2.5 text-xs font-semibold text-white shadow-md shadow-violet-600/20 hover:bg-violet-500 disabled:opacity-50"
              >
                <Save className="h-4 w-4" />
                {saving ? '保存中...' : '保存配置'}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
