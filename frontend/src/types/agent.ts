export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
}

export interface ChatSession {
  id: number;
  title: string;
  modelConfigId?: number;
  systemPrompt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface ChatMessage {
  id: number;
  sessionId: number;
  role: 'USER' | 'ASSISTANT' | 'SYSTEM';
  content: string;
  executionId?: number;
  metadataJson?: string;
  createdAt: string;
}

export interface AgentPlanStep {
  stepNo: number;
  goal: string;
  actionType: 'RAG_SEARCH' | 'TOOL_CALL' | 'SYNTHESIZE' | string;
  toolName?: string;
  toolArgs?: Record<string, unknown>;
}

export type SearchMode = 'HYBRID' | 'VECTOR' | 'KEYWORD';

export interface RagHit {
  chunkId: number;
  documentId: number;
  filename: string;
  chunkIndex: number;
  content: string;
  similarity: number;
  vectorScore?: number;
  keywordScore?: number;
  rrfScore?: number;
  matchSource?: 'BOTH' | 'VECTOR' | 'KEYWORD' | string;
}

export interface AgentStepRecord {
  id: number;
  executionId: number;
  stepIndex: number;
  stepType: string;
  state: string;
  title: string;
  toolName?: string;
  inputPayload?: string;
  outputPayload?: string;
  durationMs: number;
  createdAt: string;
}

export interface AgentExecution {
  id: number;
  sessionId: number;
  userQuery: string;
  state: string;
  planJson?: string;
  modelName?: string;
  iterationCount: number;
  totalDurationMs: number;
  errorMessage?: string;
  createdAt: string;
}

export interface AgentEvent {
  type: 'session' | 'state' | 'plan' | 'thought' | 'rag_hits' | 'tool_call' | 'tool_result' | 'token' | 'done' | 'error';
  sessionId?: number;
  executionId?: number;
  state?: string;
  stepIndex?: number;
  title?: string;
  content?: string;
  toolName?: string;
  data?: unknown;
  durationMs?: number;
  meta?: Record<string, unknown>;
}

export interface KnowledgeDocument {
  id: number;
  filename: string;
  fileType: string;
  fileSize: number;
  chunkCount: number;
  status: string;
  summary: string;
  createdAt: string;
}

export interface KnowledgeChunk {
  id: number;
  documentId: number;
  chunkIndex: number;
  content: string;
  tokenCount: number;
  metadataJson?: string;
  createdAt: string;
}

export interface ToolDescriptor {
  name: string;
  displayName: string;
  description: string;
  category: string;
  parametersSchema: Record<string, unknown>;
  exampleInput: string;
}

export interface ModelProviderConfig {
  id: number;
  name: string;
  provider: string;
  baseUrl: string;
  apiKey: string;
  chatModel: string;
  embeddingModel: string;
  temperature: number;
  maxTokens: number;
  isDefault: boolean;
  demoMode: boolean;
  enabled: boolean;
}

export interface ToolTraceItem {
  stepIndex: number;
  toolName: string;
  title: string;
  args?: unknown;
  output?: string;
  durationMs?: number;
  status: 'running' | 'done';
}

export interface LiveTraceState {
  state: string;
  plan: AgentPlanStep[];
  ragHits: RagHit[];
  tools: ToolTraceItem[];
  thoughts: string[];
  durationMs?: number;
  modelName?: string;
  demoMode?: boolean;
}
