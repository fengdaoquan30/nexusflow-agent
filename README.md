# Reasonix Agent Platform

基于 **Spring Boot 3.4 + Spring AI + PostgreSQL + pgvector + MyBatis + React + SSE** 构建的企业级智能 Agent 应用平台，完整实现 **任务规划（Plan-and-Execute）、状态机循环执行、Tool Calling 外部工具扩展、pgvector RAG 向量知识库检索、多模型动态接入与 SSE 流式交互闭环**。

---

## 核心特性

### 1. Agent 执行引擎与状态机闭环
- 定义明确的生命周期状态机：`IDLE -> PLANNING -> EXECUTING -> OBSERVING -> SYNTHESIZING -> COMPLETED / FAILED`。
- `AgentPlanner` 将复杂问题拆解为结构化执行步骤（RAG 检索 / 外部工具调用 / 综合归纳）。
- `AgentLoopOrchestrator` 结合 `maxIterations` 熔断上限防死循环，并通过 Java 21 虚拟线程异步驱动全链路执行。
- 每次执行与每个子步骤（规划、RAG 命中、工具入参/出参、耗时）全部持久化至 PostgreSQL (`agent_executions` / `agent_steps`)，支持前端随时回溯审计轨迹。

### 2. 可扩展 Tool Calling 机制
- 统一抽象 `AgentTool` 接口与 `ToolRegistry` 工具注册中心，自动扫描并暴露工具元数据与 JSON Schema。
- 内置 4 个实用工具：
  - `knowledge_search`：基于 PostgreSQL + pgvector 余弦相似度的向量知识检索工具。
  - `calculator`：安全递归下降数学表达式解析计算器（无脚本注入风险）。
  - `datetime_tool`：多时区实时时间查询与日期偏移推算。
  - `http_inspect`：公网 URL 状态码与标题探测（内置 SSRF 本机/内网段拦截）。
- 通过 `SpringAiToolBridge`（Spring AI `@Tool` 注解）桥接真实大模型原生 Function/Tool Calling，并将模型自主触发的每一次工具调用实时推送到 SSE 流。

### 3. 基于 PostgreSQL + pgvector 的 RAG 向量知识库
- 支持上传 `.txt` / `.md` / `.pdf`（Apache PDFBox）或直接录入文本。
- `TextChunker` 采用段落感知滑动窗口切分（默认 420 字符 + 80 字符重叠上下文）。
- 切片写入 PostgreSQL `vector(1536)` 字段并建立 **HNSW 余弦索引**（`vector_cosine_ops`），通过 MyBatis XML 原生 `<=>` 运算符完成 Top-K 相似度召回与阈值过滤。
- 支持真实 Embedding 模型（OpenAI / 通义千问等），并在未配置远程 Embedding 时自动回退至 1536 维中英文 N-gram 语义哈希向量，确保端到端检索开箱即用。

### 4. 多模型热切换与 SSE 流式交互
- 基于 Spring AI OpenAI 兼容协议动态创建 `ChatClient`，支持在前端页面热切换 **DeepSeek / 通义千问 DashScope / OpenAI / 自定义中转站**，同时内置 **免 Key 本地演示引擎** 方便零成本体验完整 Agent 链路。
- 后端通过 `SseEmitter` 实时推送 `session`、`state`、`plan`、`rag_hits`、`tool_call`、`tool_result`、`token`、`done` 事件；前端 React 实时渲染折叠式思考轨迹卡片、RAG 引用溯源与流式 Markdown 回答。

---

## 技术栈

| 层级 | 技术选型 |
| --- | --- |
| 后端框架 | Java 21, Spring Boot 3.4.5, Spring AI 1.0.0 |
| 数据持久层 | MyBatis 3.0.4 (XML 显式 SQL), PostgreSQL 16, pgvector (HNSW) |
| 文档解析 | Apache PDFBox 3.0.3 |
| 流式通信 | Server-Sent Events (SSE) + Virtual Threads |
| 前端界面 | React 19, TypeScript, Vite 6, Tailwind CSS 4, Lucide Icons, React Markdown |

---

## 快速启动

### 1. 启动 PostgreSQL + pgvector
方式 A（Docker Compose 一键启动）：
```bash
docker compose up -d
```

方式 B（本地便携版 PostgreSQL 16 + pgvector）：
```powershell
.\scripts\start-postgres.ps1
```
确保已创建数据库 `reasonix_agent` 且启用 `CREATE EXTENSION IF NOT EXISTS vector;`（后端启动时会自动执行 `schema.sql` 建表并初始化默认模型与示例知识库文档）。

### 2. 启动后端（Spring Boot）
```bash
cd backend
mvn spring-boot:run
```
后端默认监听 `http://127.0.0.1:8080`。

### 3. 启动前端（React + Vite）
```bash
cd frontend
npm install
npm run dev
```
浏览器打开 `http://127.0.0.1:5173` 即可体验完整平台！

---

## 目录结构

```text
reasonix-agent-platform/
├── docker-compose.yml              # pgvector/pgvector:pg16 容器编排
├── scripts/                        # Windows 本地 PostgreSQL 启停脚本
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/reasonix/agent/
│       │   ├── config/             # CORS、全局异常处理、属性配置
│       │   ├── controller/         # SSE 对话 / 会话 / 知识库 / 工具 / 模型 REST API
│       │   ├── domain/             # Entity / Enum (AgentState, StepType) / DTO
│       │   ├── engine/             # AgentPlanner, AgentLoopOrchestrator, SseEventPublisher
│       │   ├── llm/                # ModelRouterService, EmbeddingService
│       │   ├── mapper/             # MyBatis Mapper 接口
│       │   ├── rag/                # DocumentParser, TextChunker, KnowledgeBaseService
│       │   ├── service/            # SessionService, ModelConfigService, DataSeedService
│       │   └── tool/               # AgentTool, ToolRegistry, SpringAiToolBridge & 内置工具
│       └── resources/
│           ├── application.yml
│           ├── schema.sql          # PostgreSQL 建表与 pgvector HNSW 索引
│           └── mapper/*.xml        # MyBatis XML（含 pgvector <=> 余弦检索 SQL）
└── frontend/
    └── src/
        ├── api/client.ts           # REST & SSE 流式解析客户端
        ├── types/agent.ts          # TypeScript 领域类型
        └── components/             # Sidebar / ChatWorkspace / KnowledgePanel / ToolsPanel / ModelsPanel
```
