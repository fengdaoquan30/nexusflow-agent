# NexusFlow Agent · 企业级多模型智能体编排平台

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.5-6DB33F?logo=springboot&logoColor=white)
![Spring AI](https://img.shields.io/badge/Spring%20AI-1.0.0-6DB33F?logo=spring&logoColor=white)
![PostgreSQL pgvector](https://img.shields.io/badge/PostgreSQL-16%20%2B%20pgvector-336791?logo=postgresql&logoColor=white)
![MyBatis](https://img.shields.io/badge/MyBatis-3.0.4-C71D23)
![React](https://img.shields.io/badge/React-19%20%2B%20TypeScript-61DAFB?logo=react&logoColor=black)
![OpenAPI 3](https://img.shields.io/badge/OpenAPI-3.1%20Swagger%20UI-85EA2D?logo=swagger&logoColor=black)

基于 **Spring Boot 3.4 + Spring AI + PostgreSQL + pgvector + MyBatis + React + SSE** 构建的企业级智能 Agent 编排平台，完整落地 **任务规划（Plan-and-Execute）、状态机循环执行、Tool Calling 外部工具扩展、pgvector RAG 向量知识库检索、多模型热切换与 SSE 流式可视化交互闭环**。

---

## 系统架构图

```mermaid
flowchart TB
    subgraph FE["前端工作台 (React 19 + TypeScript + Vite + TailwindCSS)"]
        UI1["多轮流式对话 & 思考轨迹面板"]
        UI2["RAG 知识库管理 & 向量检索测试"]
        UI3["Tool Calling 调试中心"]
        UI4["多模型动态路由配置"]
    end

    subgraph API["Web & 流式接入层 (Spring Boot 3.4 + OpenAPI 3)"]
        C1["AgentChatController (SSE /api/agent/stream)"]
        C2["SessionController / KnowledgeController"]
        C3["ToolController / ModelConfigController"]
        SW["Swagger UI (/swagger-ui.html)"]
    end

    subgraph CORE["Agent 核心编排引擎 (Java 21 Virtual Threads)"]
        PLAN["AgentPlanner (任务拆解与规划)"]
        ORCH["AgentLoopOrchestrator (状态机与防死循环控制)"]
        SSE["SseEventPublisher (实时事件推送)"]
        TOOLS["ToolRegistry + SpringAiToolBridge (@Tool)"]
        RAG["KnowledgeBaseService (PDFBox 解析 + 滑动窗口切分)"]
        ROUTER["ModelRouterService + EmbeddingService"]
    end

    subgraph DATA["存储与外部模型"]
        PG[("PostgreSQL 16 + pgvector\nMyBatis 业务表 + HNSW 1536d 向量索引")]
        LLM["OpenAI / DeepSeek / 通义千问 / 自定义中转站\n(OpenAI 兼容协议 + 免 Key 本地演示引擎)"]
    end

    FE -->|"REST JSON / SSE EventStream"| API
    C1 --> ORCH
    C2 --> RAG
    C3 --> TOOLS
    C3 --> ROUTER
    ORCH --> PLAN
    ORCH --> RAG
    ORCH --> TOOLS
    ORCH --> ROUTER
    ORCH --> SSE
    RAG --> PG
    ORCH -->|"MyBatis XML"| PG
    ROUTER -->|"Spring AI ChatClient"| LLM
```

---

## Agent 状态机与循环执行流程

```mermaid
stateDiagram-v2
    [*] --> IDLE: 接收用户请求并创建 Execution
    IDLE --> PLANNING: 进入任务规划阶段
    PLANNING --> EXECUTING: 输出结构化子步骤 (PLAN)
    EXECUTING --> OBSERVING: 执行 pgvector RAG 检索 / Tool Calling
    OBSERVING --> EXECUTING: 仍有待执行步骤且未超 maxIterations
    OBSERVING --> SYNTHESIZING: 收集完毕或触发循环熔断上限
    SYNTHESIZING --> COMPLETED: SSE 逐 Token 流式生成并持久化消息
    PLANNING --> FAILED: 规划异常
    EXECUTING --> FAILED: 工具或检索致命异常
    SYNTHESIZING --> FAILED: 模型流式输出异常
    COMPLETED --> [*]
    FAILED --> [*]
```

---

## 核心界面实机预览

### 1. 多轮流式对话、多工具协同与 5 步全链路审计轨迹
![NexusFlow Agent 流式对话与执行轨迹](docs/images/chat-workspace.png)

### 2. PostgreSQL + pgvector RAG 知识库与余弦相似度实时检索
![RAG 向量知识库管理与检索测试](docs/images/rag-knowledge.png)

### 3. Tool Calling 工具注册中心与在线单步调试
![Tool Calling 注册中心与调试台](docs/images/tools-center.png)

### 4. OpenAPI 3.1 / Swagger UI 自动接口文档
![Swagger UI OpenAPI 3 接口文档](docs/images/swagger-docs.png)

---

## 核心技术亮点

### 1. Agent 执行引擎与全链路可观测性
- 明确的状态机生命周期：`IDLE → PLANNING → EXECUTING → OBSERVING → SYNTHESIZING → COMPLETED / FAILED`。
- `AgentLoopOrchestrator` 使用 **Java 21 虚拟线程** 异步驱动执行，不阻塞 Tomcat 工作线程，并内置 `maxIterations` 熔断策略防止工具死循环。
- 每一次会话执行与子步骤（任务规划、RAG 命中、工具入参/出参、单步耗时）完整落盘 PostgreSQL（`agent_executions` / `agent_steps`），前端可随时展开历史审计轨迹。

### 2. 可扩展 Tool Calling 机制
- 定义统一抽象接口 `AgentTool` 与 `ToolRegistry` 注册中心，自动扫描 Spring Bean 并向前端暴露标准 JSON Schema。
- 内置 4 个生产级示例工具：
  - `knowledge_search`：调用 `pgvector` HNSW 索引执行 Top-K 余弦检索。
  - `calculator`：安全递归下降数学表达式解析器（杜绝 `ScriptEngine` 注入风险）。
  - `datetime_tool`：多时区实时时间与日期偏移计算。
  - `http_inspect`：公网 URL 状态码与标题探测（内置 SSRF 回环/私网段地址拦截）。
- 接入真实大模型时，通过 `SpringAiToolBridge`（Spring AI `@Tool` 注解）桥接原生 Tool Calling 链路，并将模型自主触发的每一次工具调用实时推送至 SSE 事件流。

### 3. PostgreSQL + pgvector RAG 检索增强
- 支持上传 `.txt` / `.md` / `.pdf`（Apache PDFBox 3.0）或直接粘贴 Markdown 文本。
- `TextChunker` 实现段落感知滑动窗口切分（420 字符 + 80 字符重叠上下文）。
- 向量写入 `vector(1536)` 字段并构建 **HNSW 余弦索引（`vector_cosine_ops`）**，通过 MyBatis XML 显式编写 `<=>` 余弦距离排序与阈值过滤 SQL。
- 优先调用远程 Embedding 模型（OpenAI / 通义千问等），未配置时自动平滑降级为 1536 维中英文 N-gram 语义哈希向量，保证开箱即用。

### 4. 多模型动态热切换与 SSE 流式协议
- `ModelRouterService` 基于 Spring AI `OpenAiApi` 工厂动态构建多厂商 `ChatClient`，支持前端一键切换 **DeepSeek / 通义千问 DashScope / OpenAI / 自定义中转站**，并内置 **免 Key 本地演示引擎** 零成本体验完整闭环。
- 后端通过 `SseEmitter` 推送 `session`、`state`、`plan`、`rag_hits`、`tool_call`、`tool_result`、`token`、`done` 等标准结构化事件，API 密钥在查询接口自动脱敏返回。

---

## 技术栈一览

| 层级 | 技术选型 |
| --- | --- |
| 后端框架 | Java 21, Spring Boot 3.4.5, Spring AI 1.0.0 |
| 数据持久层 | MyBatis 3.0.4 (XML 显式 SQL), PostgreSQL 16, pgvector (HNSW) |
| 文档解析 | Apache PDFBox 3.0.3 |
| 接口文档 | SpringDoc OpenAPI 3.1 + Swagger UI |
| 流式通信 | Server-Sent Events (SSE) + Virtual Threads |
| 前端界面 | React 19, TypeScript, Vite 6, Tailwind CSS 4, Lucide Icons, React Markdown |

---

## 快速启动

### 1. 启动 PostgreSQL + pgvector
方式 A（Docker Compose 一键启动）：
```bash
docker compose up -d
```

方式 B（Windows 本地便携版 PostgreSQL 16 + pgvector）：
```powershell
.\scripts\start-postgres.ps1
```
确保已创建数据库 `nexusflow_agent` 并启用 `CREATE EXTENSION IF NOT EXISTS vector;`（后端启动时会自动执行 `schema.sql` 建表并初始化默认模型与示例知识库文档）。

### 2. 启动后端（Spring Boot）
```bash
cd backend
mvn spring-boot:run
```
- 后端 API 地址：`http://127.0.0.1:8080`
- Swagger UI 接口文档：`http://127.0.0.1:8080/swagger-ui.html`
- OpenAPI JSON：`http://127.0.0.1:8080/v3/api-docs`

### 3. 启动前端（React + Vite）
```bash
cd frontend
npm install
npm run dev
```
浏览器打开 `http://127.0.0.1:5173` 即可体验完整平台。

---

## 项目目录结构

```text
nexusflow-agent/
├── docker-compose.yml              # pgvector/pgvector:pg16 容器编排
├── docs/images/                    # README 实机运行高清截图
├── scripts/                        # Windows 本地 PostgreSQL 启停脚本
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/nexusflow/agent/
│       │   ├── config/             # CORS、OpenAPI 3 配置、全局异常处理、属性配置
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
