import { useEffect, useRef, useState } from 'react';
import {
  Database,
  FileText,
  Layers,
  Loader2,
  PlusCircle,
  Search,
  Trash2,
  Upload,
} from 'lucide-react';
import { api } from '../api/client';
import type { KnowledgeChunk, KnowledgeDocument, RagHit, SearchMode } from '../types/agent';

export function KnowledgePanel() {
  const [docs, setDocs] = useState<KnowledgeDocument[]>([]);
  const [selectedDocId, setSelectedDocId] = useState<number | null>(null);
  const [chunks, setChunks] = useState<KnowledgeChunk[]>([]);
  const [loading, setLoading] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Quick text ingest
  const [showTextModal, setShowTextModal] = useState(false);
  const [noteTitle, setNoteTitle] = useState('custom-note.md');
  const [noteContent, setNoteContent] = useState('');

  // pgvector + Hybrid RRF search playground
  const [searchQuery, setSearchQuery] = useState('Agent 状态机和 HNSW 向量索引是如何实现的？');
  const [searchMode, setSearchMode] = useState<SearchMode>('HYBRID');
  const [searchHits, setSearchHits] = useState<RagHit[]>([]);
  const [searching, setSearching] = useState(false);

  const fileInputRef = useRef<HTMLInputElement>(null);

  const loadDocuments = async () => {
    setLoading(true);
    try {
      const list = await api.listDocuments();
      setDocs(list);
      if (list.length > 0 && selectedDocId == null) {
        selectDocument(list[0].id);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '加载文档失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDocuments();
  }, []);

  const selectDocument = async (docId: number) => {
    setSelectedDocId(docId);
    try {
      const data = await api.listChunks(docId);
      setChunks(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : '加载切片失败');
    }
  };

  const handleFileUpload = async (file: File) => {
    setUploading(true);
    setError(null);
    try {
      const created = await api.uploadDocument(file);
      await loadDocuments();
      await selectDocument(created.id);
    } catch (err) {
      setError(err instanceof Error ? err.message : '上传解析失败');
    } finally {
      setUploading(false);
    }
  };

  const handleIngestText = async () => {
    if (!noteContent.trim()) return;
    setUploading(true);
    setError(null);
    try {
      const created = await api.ingestTextDocument(noteTitle.trim() || 'note.md', noteContent);
      setNoteContent('');
      setShowTextModal(false);
      await loadDocuments();
      await selectDocument(created.id);
    } catch (err) {
      setError(err instanceof Error ? err.message : '文本入库失败');
    } finally {
      setUploading(false);
    }
  };

  const handleDelete = async (docId: number) => {
    try {
      await api.deleteDocument(docId);
      const next = docs.filter((d) => d.id !== docId);
      setDocs(next);
      if (selectedDocId === docId) {
        setSelectedDocId(next[0]?.id ?? null);
        if (next[0]) selectDocument(next[0].id);
        else setChunks([]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : '删除失败');
    }
  };

  const handleVectorSearch = async (overrideMode?: SearchMode) => {
    if (!searchQuery.trim()) return;
    const mode = overrideMode ?? searchMode;
    setSearching(true);
    setError(null);
    try {
      const hits = await api.searchKnowledge(searchQuery.trim(), 4, 0.05, mode);
      setSearchHits(hits);
    } catch (err) {
      setError(err instanceof Error ? err.message : '检索失败');
    } finally {
      setSearching(false);
    }
  };

  return (
    <div className="flex h-screen flex-1 flex-col overflow-hidden bg-slate-950">
      {/* Header */}
      <header className="flex items-center justify-between border-b border-slate-800/80 px-6 py-4">
        <div className="flex items-center gap-3">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-cyan-500/15 text-cyan-400 ring-1 ring-cyan-500/30">
            <Database className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-semibold text-white">RAG 向量知识库（PostgreSQL + pgvector）</h2>
            <p className="text-xs text-slate-400">
              支持 TXT / Markdown / PDF 自动切片、1536 维向量化与 HNSW 余弦相似度检索
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2.5">
          <button
            onClick={() => setShowTextModal((v) => !v)}
            className="flex items-center gap-1.5 rounded-xl border border-slate-700 bg-slate-800/80 px-3.5 py-2 text-xs font-medium text-slate-200 transition hover:bg-slate-700"
          >
            <PlusCircle className="h-4 w-4 text-cyan-400" />
            粘贴文本入库
          </button>
          <input
            ref={fileInputRef}
            type="file"
            accept=".txt,.md,.pdf,.json,.csv"
            className="hidden"
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) handleFileUpload(f);
              e.target.value = '';
            }}
          />
          <button
            onClick={() => fileInputRef.current?.click()}
            disabled={uploading}
            className="flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-medium text-white shadow-md shadow-indigo-600/20 transition hover:bg-indigo-500 disabled:opacity-60"
          >
            {uploading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Upload className="h-4 w-4" />}
            上传文档 (TXT/MD/PDF)
          </button>
        </div>
      </header>

      {error && (
        <div className="mx-6 mt-4 rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-xs text-rose-300">
          {error}
        </div>
      )}

      {showTextModal && (
        <div className="mx-6 mt-4 rounded-2xl border border-indigo-500/30 bg-slate-900/90 p-4">
          <div className="mb-3 flex items-center justify-between">
            <span className="text-sm font-medium text-white">直接录入文本到 pgvector 向量库</span>
            <input
              value={noteTitle}
              onChange={(e) => setNoteTitle(e.target.value)}
              placeholder="文档名称，如 guide.md"
              className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-1.5 text-xs text-slate-200 outline-none focus:border-indigo-500"
            />
          </div>
          <textarea
            value={noteContent}
            onChange={(e) => setNoteContent(e.target.value)}
            rows={4}
            placeholder="粘贴 Markdown / 技术文档 / 业务规则文本，系统将自动分块并向量化写入 PostgreSQL..."
            className="w-full rounded-xl border border-slate-700 bg-slate-950 p-3 text-xs text-slate-200 outline-none focus:border-indigo-500"
          />
          <div className="mt-3 flex justify-end gap-2">
            <button
              onClick={() => setShowTextModal(false)}
              className="rounded-lg px-3 py-1.5 text-xs text-slate-400 hover:text-slate-200"
            >
              取消
            </button>
            <button
              onClick={handleIngestText}
              disabled={uploading || !noteContent.trim()}
              className="rounded-lg bg-cyan-600 px-4 py-1.5 text-xs font-medium text-white hover:bg-cyan-500 disabled:opacity-50"
            >
              立即向量化入库
            </button>
          </div>
        </div>
      )}

      {/* Main Content Grid */}
      <div className="grid flex-1 grid-cols-1 gap-5 overflow-y-auto p-6 lg:grid-cols-12 lg:overflow-hidden">
        {/* Left: Documents List */}
        <div className="flex flex-col overflow-hidden rounded-2xl border border-slate-800/80 bg-slate-900/50 lg:col-span-4">
          <div className="flex items-center justify-between border-b border-slate-800/80 px-4 py-3">
            <span className="text-xs font-semibold text-slate-300">已索引文档 ({docs.length})</span>
            {loading && <Loader2 className="h-3.5 w-3.5 animate-spin text-slate-400" />}
          </div>
          <div className="flex-1 space-y-2 overflow-y-auto p-3">
            {docs.map((doc) => (
              <div
                key={doc.id}
                onClick={() => selectDocument(doc.id)}
                className={`group cursor-pointer rounded-xl border p-3 transition ${
                  selectedDocId === doc.id
                    ? 'border-indigo-500/50 bg-indigo-500/10'
                    : 'border-slate-800 bg-slate-900/80 hover:border-slate-700'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="flex min-w-0 items-center gap-2">
                    <FileText className="h-4 w-4 shrink-0 text-cyan-400" />
                    <span className="truncate text-sm font-medium text-slate-100">{doc.filename}</span>
                  </div>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      handleDelete(doc.id);
                    }}
                    className="rounded p-1 text-slate-500 opacity-0 transition hover:bg-rose-500/20 hover:text-rose-400 group-hover:opacity-100"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
                <p className="mt-1.5 line-clamp-2 text-xs text-slate-400">{doc.summary}</p>
                <div className="mt-2.5 flex items-center gap-2 text-[11px] text-slate-500">
                  <span className="rounded bg-slate-800 px-1.5 py-0.5 uppercase text-slate-300">
                    {doc.fileType}
                  </span>
                  <span>{doc.chunkCount} 个向量切片</span>
                  <span className="ml-auto text-emerald-400">{doc.status}</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Middle: Document Chunks */}
        <div className="flex flex-col overflow-hidden rounded-2xl border border-slate-800/80 bg-slate-900/50 lg:col-span-4">
          <div className="flex items-center gap-2 border-b border-slate-800/80 px-4 py-3">
            <Layers className="h-4 w-4 text-indigo-400" />
            <span className="text-xs font-semibold text-slate-300">文档切片详情 ({chunks.length})</span>
          </div>
          <div className="flex-1 space-y-2.5 overflow-y-auto p-3">
            {chunks.length === 0 ? (
              <div className="py-12 text-center text-xs text-slate-500">选择左侧文档查看 pgvector 切片</div>
            ) : (
              chunks.map((c) => (
                <div
                  key={c.id}
                  className="rounded-xl border border-slate-800/90 bg-slate-950/70 p-3 text-xs leading-relaxed text-slate-300"
                >
                  <div className="mb-1.5 flex items-center justify-between text-[11px] text-slate-500">
                    <span className="font-mono text-indigo-300">Chunk #{c.chunkIndex + 1}</span>
                    <span>~{c.tokenCount} tokens</span>
                  </div>
                  <p className="whitespace-pre-wrap">{c.content}</p>
                </div>
              ))
            )}
          </div>
        </div>

        {/* Right: Hybrid RRF / Vector / Keyword Search Playground */}
        <div className="flex flex-col overflow-hidden rounded-2xl border border-slate-800/80 bg-slate-900/50 lg:col-span-4">
          <div className="flex items-center justify-between border-b border-slate-800/80 px-4 py-3">
            <div className="flex items-center gap-2">
              <Search className="h-4 w-4 text-emerald-400" />
              <span className="text-xs font-semibold text-slate-300">Hybrid RAG 实时对比检索</span>
            </div>
            <span className="font-mono text-[10px] text-slate-500">RRF k=60</span>
          </div>
          <div className="space-y-2.5 border-b border-slate-800/70 p-3">
            {/* 3-Mode Switcher */}
            <div className="grid grid-cols-3 gap-1 rounded-xl bg-slate-950 p-1 text-[11px]">
              {(
                [
                  { id: 'HYBRID', label: '混合 RRF' },
                  { id: 'VECTOR', label: '纯向量' },
                  { id: 'KEYWORD', label: '纯关键词' },
                ] as { id: SearchMode; label: string }[]
              ).map((m) => (
                <button
                  key={m.id}
                  onClick={() => {
                    setSearchMode(m.id);
                    if (searchHits.length > 0) {
                      handleVectorSearch(m.id);
                    }
                  }}
                  className={`rounded-lg py-1 font-medium transition ${
                    searchMode === m.id
                      ? 'bg-emerald-600 text-white shadow'
                      : 'text-slate-400 hover:text-slate-200'
                  }`}
                >
                  {m.label}
                </button>
              ))}
            </div>
            <div className="flex gap-2">
              <input
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && handleVectorSearch()}
                placeholder="输入问题或专有名词（如 HNSW / SSRF）..."
                className="min-w-0 flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-slate-100 outline-none focus:border-emerald-500"
              />
              <button
                onClick={() => handleVectorSearch()}
                disabled={searching}
                className="flex shrink-0 items-center gap-1 rounded-xl bg-emerald-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-emerald-500 disabled:opacity-50"
              >
                {searching ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Search className="h-3.5 w-3.5" />}
                检索
              </button>
            </div>
          </div>
          <div className="flex-1 space-y-2.5 overflow-y-auto p-3">
            {searchHits.length === 0 ? (
              <div className="py-12 text-center text-xs text-slate-500">
                点击「检索」可自由切换「混合 RRF / 纯向量 / 纯关键词」，实时观察双路召回与重排得分
              </div>
            ) : (
              searchHits.map((hit, idx) => {
                const badgeStyle =
                  hit.matchSource === 'BOTH'
                    ? 'bg-cyan-500/20 text-cyan-300 ring-1 ring-cyan-500/40'
                    : hit.matchSource === 'KEYWORD'
                    ? 'bg-amber-500/20 text-amber-300 ring-1 ring-amber-500/40'
                    : 'bg-indigo-500/20 text-indigo-300 ring-1 ring-indigo-500/40';
                const badgeText =
                  hit.matchSource === 'BOTH'
                    ? '双路共振 BOTH'
                    : hit.matchSource === 'KEYWORD'
                    ? '关键词 KEYWORD'
                    : '语义 VECTOR';
                return (
                  <div
                    key={`${hit.chunkId}-${idx}`}
                    className="rounded-xl border border-emerald-500/25 bg-emerald-500/5 p-3 text-xs"
                  >
                    <div className="mb-1.5 flex items-center justify-between gap-2">
                      <span className="truncate font-medium text-emerald-300">
                        #{idx + 1} {hit.filename} · 片段 {hit.chunkIndex + 1}
                      </span>
                      <span className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-medium ${badgeStyle}`}>
                        {badgeText}
                      </span>
                    </div>
                    <div className="mb-2 flex flex-wrap items-center gap-1.5 font-mono text-[10px]">
                      <span className="rounded bg-emerald-500/20 px-1.5 py-0.5 text-emerald-300">
                        综合 {(hit.similarity * 100).toFixed(1)}%
                      </span>
                      {hit.vectorScore != null && (
                        <span className="rounded bg-indigo-500/15 px-1.5 py-0.5 text-indigo-300">
                          向量 {(hit.vectorScore * 100).toFixed(1)}%
                        </span>
                      )}
                      {hit.keywordScore != null && (
                        <span className="rounded bg-amber-500/15 px-1.5 py-0.5 text-amber-300">
                          关键词 {(hit.keywordScore * 100).toFixed(1)}%
                        </span>
                      )}
                      {hit.rrfScore != null && (
                        <span className="rounded bg-slate-800 px-1.5 py-0.5 text-slate-300">
                          RRF {hit.rrfScore.toFixed(4)}
                        </span>
                      )}
                    </div>
                    <p className="whitespace-pre-wrap leading-relaxed text-slate-300">{hit.content}</p>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
