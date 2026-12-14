package com.nexusflow.agent.service;

import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.mapper.KnowledgeDocumentMapper;
import com.nexusflow.agent.mapper.ModelProviderConfigMapper;
import com.nexusflow.agent.rag.KnowledgeBaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeedService implements ApplicationRunner {

    private final ModelProviderConfigMapper modelConfigMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeBaseService knowledgeBaseService;

    @Override
    public void run(ApplicationArguments args) {
        seedModelPresets();
        seedKnowledgeBase();
    }

    private void seedModelPresets() {
        if (!modelConfigMapper.findAll().isEmpty()) {
            return;
        }
        modelConfigMapper.insert(ModelProviderConfig.builder()
                .name("NexusFlow 本地演示引擎 (免 Key)")
                .provider("DEMO")
                .baseUrl("local://nexusflow-demo")
                .apiKey("")
                .chatModel("nexusflow-demo-v1")
                .embeddingModel("local-semantic-1536")
                .temperature(0.3)
                .maxTokens(2048)
                .isDefault(true)
                .demoMode(true)
                .enabled(true)
                .build());

        modelConfigMapper.insert(ModelProviderConfig.builder()
                .name("DeepSeek-V3 / Chat")
                .provider("DEEPSEEK")
                .baseUrl("https://api.deepseek.com")
                .apiKey("")
                .chatModel("deepseek-chat")
                .embeddingModel("local-semantic-1536")
                .temperature(0.3)
                .maxTokens(4096)
                .isDefault(false)
                .demoMode(false)
                .enabled(true)
                .build());

        modelConfigMapper.insert(ModelProviderConfig.builder()
                .name("通义千问 Qwen-Plus (DashScope)")
                .provider("DASHSCOPE")
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode")
                .apiKey("")
                .chatModel("qwen-plus")
                .embeddingModel("text-embedding-v3")
                .temperature(0.3)
                .maxTokens(4096)
                .isDefault(false)
                .demoMode(false)
                .enabled(true)
                .build());

        modelConfigMapper.insert(ModelProviderConfig.builder()
                .name("OpenAI GPT-4o-mini")
                .provider("OPENAI")
                .baseUrl("https://api.openai.com")
                .apiKey("")
                .chatModel("gpt-4o-mini")
                .embeddingModel("text-embedding-3-small")
                .temperature(0.3)
                .maxTokens(4096)
                .isDefault(false)
                .demoMode(false)
                .enabled(true)
                .build());

        log.info("Seeded default multi-model provider configurations.");
    }

    private void seedKnowledgeBase() {
        if (documentMapper.countAll() > 0) {
            return;
        }

        String archDoc = """
                # NexusFlow Agent 核心架构说明

                ## 1. Agent 执行流程与状态机设计
                NexusFlow Agent 采用 Plan-and-Execute 与 ReAct 结合的闭环执行引擎，定义了明确的状态流转：
                IDLE -> PLANNING -> EXECUTING -> OBSERVING -> SYNTHESIZING -> COMPLETED / FAILED。
                每次执行都会创建一条 agent_executions 主记录，并将规划、知识检索、工具调用、观测与最终回复全链路写入 agent_steps 审计表。
                引擎通过 maxIterations 参数防止工具调用陷入死循环，保障服务稳定性。

                ## 2. Tool Calling 可扩展机制
                系统定义了统一的 AgentTool 接口与 ToolRegistry 工具注册中心，自动扫描并注册所有工具 Bean，包括：
                - knowledge_search：调用 pgvector 向量知识库执行 Top-K 余弦检索。
                - calculator：基于递归下降解析的安全科学计算器，避免脚本注入风险。
                - datetime_tool：支持多时区与天数偏移的日期推算。
                - http_inspect：支持 SSRF 内网防护的公网网页状态与标题探测。
                在接入真实大模型时，通过 SpringAiToolBridge 注解 @Tool 无缝桥接至 Spring AI 原生 Tool Calling 链路。

                ## 3. 基于 PostgreSQL + pgvector 的 RAG 检索增强问答
                上传 TXT、Markdown 或 PDF 文档后，DocumentParser 提取纯文本，TextChunker 按 420 字符滑动窗口与 80 字符重叠度进行段落感知切分。
                切片经 EmbeddingService 生成 1536 维向量并写入 PostgreSQL 的 vector(1536) 字段，建立 HNSW 余弦索引（vector_cosine_ops）。
                查询时通过 MyBatis 执行原生 `<=>` 余弦距离排序与阈值过滤，将高相关上下文连同文档来源一并注入模型提示词。

                ## 4. 多模型接入与 SSE 流式交互
                ModelRouterService 基于 Spring AI OpenAiApi 工厂动态构建多厂商模型客户端，支持 OpenAI、DeepSeek、通义千问及中转站 API 随时热切换。
                前端通过 SSE（Server-Sent Events）订阅 session、state、plan、rag_hits、tool_call、tool_result、token 和 done 事件，实现思考轨迹与文本流实时可视化。
                """;

        String opsDoc = """
                # NexusFlow 平台接口与运维规范

                ## 1. 数据库选型与持久化分层
                平台统一使用 PostgreSQL 16 + pgvector 扩展，同时承担关系型业务数据与高维向量检索存储，降低运维复杂度。
                业务层采用 MyBatis XML 显式编写 SQL，对会话列表、多轮消息历史窗口（默认保留最近 10 轮）、执行步骤日志与向量相似度检索进行精确控制。

                ## 2. 常见排查指南
                - 向量维度不匹配：EmbeddingService 自动执行 L2 归一化与 1536 维对齐，兼容不同厂商的 Embedding 模型维度。
                - 流式连接超时：AgentChatController 为 SseEmitter 设置 5 分钟超时并使用 Java 21 虚拟线程异步执行，避免阻塞 Tomcat 工作线程。
                - 安全防护：所有模型密钥在接口返回时统一脱敏展示，http_inspect 工具禁止访问 loopback 与内网私网段 IP。
                """;

        knowledgeBaseService.ingestText("nexusflow-architecture.md", "md", 0, archDoc);
        knowledgeBaseService.ingestText("nexusflow-ops-guide.md", "md", 0, opsDoc);
        log.info("Seeded initial pgvector RAG knowledge base documents.");
    }
}
