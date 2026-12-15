import type {
  AgentEvent,
  AgentExecution,
  AgentStepRecord,
  ApiResponse,
  ChatMessage,
  ChatSession,
  KnowledgeChunk,
  KnowledgeDocument,
  ModelProviderConfig,
  RagHit,
  SearchMode,
  ToolDescriptor,
} from '../types/agent';

const API_BASE = '/api';

async function requestJson<T>(url: string, options?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${url}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(options?.headers || {}),
    },
    ...options,
  });
  const payload = (await res.json()) as ApiResponse<T>;
  if (!res.ok || !payload.success) {
    throw new Error(payload.message || `请求失败 (${res.status})`);
  }
  return payload.data;
}

export const api = {
  // Sessions
  listSessions: () => requestJson<ChatSession[]>('/sessions'),
  createSession: (title?: string, modelConfigId?: number) =>
    requestJson<ChatSession>('/sessions', {
      method: 'POST',
      body: JSON.stringify({ title: title || '新对话', modelConfigId }),
    }),
  deleteSession: (id: number) =>
    requestJson<void>(`/sessions/${id}`, { method: 'DELETE' }),
  getSessionMessages: (id: number) =>
    requestJson<ChatMessage[]>(`/sessions/${id}/messages`),
  getExecutionDetail: (executionId: number) =>
    requestJson<{ execution: AgentExecution; steps: AgentStepRecord[] }>(
      `/agent/executions/${executionId}`
    ),

  // Knowledge Base (pgvector RAG)
  listDocuments: () => requestJson<KnowledgeDocument[]>('/knowledge/documents'),
  uploadDocument: async (file: File): Promise<KnowledgeDocument> => {
    const form = new FormData();
    form.append('file', file);
    const res = await fetch(`${API_BASE}/knowledge/documents/upload`, {
      method: 'POST',
      body: form,
    });
    const payload = (await res.json()) as ApiResponse<KnowledgeDocument>;
    if (!res.ok || !payload.success) {
      throw new Error(payload.message || '上传失败');
    }
    return payload.data;
  },
  ingestTextDocument: (filename: string, content: string) =>
    requestJson<KnowledgeDocument>('/knowledge/documents/text', {
      method: 'POST',
      body: JSON.stringify({ filename, content }),
    }),
  listChunks: (docId: number) =>
    requestJson<KnowledgeChunk[]>(`/knowledge/documents/${docId}/chunks`),
  deleteDocument: (docId: number) =>
    requestJson<void>(`/knowledge/documents/${docId}`, { method: 'DELETE' }),
  searchKnowledge: (query: string, topK = 4, minSimilarity = 0.08, searchMode: SearchMode = 'HYBRID') =>
    requestJson<RagHit[]>('/knowledge/search', {
      method: 'POST',
      body: JSON.stringify({ query, topK, minSimilarity, searchMode }),
    }),

  // Tool Calling
  listTools: () => requestJson<ToolDescriptor[]>('/tools'),
  invokeTool: (toolName: string, args: Record<string, unknown>) =>
    requestJson<{ toolName: string; output: string; durationMs: number }>(
      `/tools/${encodeURIComponent(toolName)}/invoke`,
      {
        method: 'POST',
        body: JSON.stringify(args),
      }
    ),

  // Multi-Model Configs
  listModels: () => requestJson<ModelProviderConfig[]>('/models'),
  createModel: (payload: Partial<ModelProviderConfig>) =>
    requestJson<ModelProviderConfig>('/models', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  updateModel: (id: number, payload: Partial<ModelProviderConfig>) =>
    requestJson<ModelProviderConfig>(`/models/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  setDefaultModel: (id: number) =>
    requestJson<void>(`/models/${id}/default`, { method: 'POST' }),
  deleteModel: (id: number) =>
    requestJson<void>(`/models/${id}`, { method: 'DELETE' }),

  // SSE Streaming Chat
  streamAgentChat: async (
    payload: {
      sessionId?: number;
      query: string;
      modelConfigId?: number;
      enableRag: boolean;
      enableTools: boolean;
      topK: number;
      searchMode?: SearchMode;
    },
    onEvent: (event: AgentEvent) => void,
    signal?: AbortSignal
  ) => {
    const res = await fetch(`${API_BASE}/agent/stream`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream',
      },
      body: JSON.stringify(payload),
      signal,
    });

    if (!res.ok || !res.body) {
      throw new Error(`SSE 连接失败 (${res.status})`);
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder('utf-8');
    let buffer = '';

    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });

      const blocks = buffer.split(/\r?\n\r?\n/);
      buffer = blocks.pop() ?? '';

      for (const block of blocks) {
        const lines = block.split(/\r?\n/);
        const dataLines: string[] = [];
        for (const line of lines) {
          if (line.startsWith('data:')) {
            dataLines.push(line.slice(5).trimStart());
          }
        }
        if (dataLines.length === 0) continue;
        const jsonStr = dataLines.join('\n');
        try {
          const evt = JSON.parse(jsonStr) as AgentEvent;
          onEvent(evt);
        } catch {
          // ignore non-json heartbeat lines
        }
      }
    }
  },
};
