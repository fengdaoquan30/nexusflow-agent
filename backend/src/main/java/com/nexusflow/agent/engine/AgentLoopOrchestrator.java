package com.nexusflow.agent.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.config.NexusFlowProperties;
import com.nexusflow.agent.domain.dto.AgentEvent;
import com.nexusflow.agent.domain.dto.ChatStreamRequest;
import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.entity.AgentExecution;
import com.nexusflow.agent.domain.entity.AgentStep;
import com.nexusflow.agent.domain.entity.ChatMessage;
import com.nexusflow.agent.domain.entity.ChatSession;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.domain.enums.AgentState;
import com.nexusflow.agent.domain.enums.MessageRole;
import com.nexusflow.agent.domain.enums.SearchMode;
import com.nexusflow.agent.domain.enums.StepType;
import com.nexusflow.agent.llm.ModelRouterService;
import com.nexusflow.agent.mapper.AgentExecutionMapper;
import com.nexusflow.agent.mapper.AgentStepMapper;
import com.nexusflow.agent.mapper.ChatMessageMapper;
import com.nexusflow.agent.mapper.ChatSessionMapper;
import com.nexusflow.agent.rag.KnowledgeBaseService;
import com.nexusflow.agent.tool.SpringAiToolBridge;
import com.nexusflow.agent.tool.ToolRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NexusFlow Agent 核心执行编排引擎：
 * 完整实现「任务规划 (PLANNING) -> 循环执行与工具调用 (EXECUTING) -> 观察反思 (OBSERVING) -> 流式综合输出 (SYNTHESIZING) -> 终态归档 (COMPLETED/FAILED)」闭环。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentLoopOrchestrator {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final AgentExecutionMapper executionMapper;
    private final AgentStepMapper stepMapper;
    private final ModelRouterService modelRouterService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final ToolRegistry toolRegistry;
    private final AgentPlanner agentPlanner;
    private final NexusFlowProperties properties;
    private final ObjectMapper objectMapper;

    public SseEmitter executeStream(ChatStreamRequest request) {
        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);
        SseEventPublisher publisher = new SseEventPublisher(emitter, objectMapper);

        executor.submit(() -> runAgentLoop(request, publisher));
        return emitter;
    }

    private void runAgentLoop(ChatStreamRequest request, SseEventPublisher publisher) {
        AgentContext ctx = null;
        try {
            // 0. 解析会话与模型配置
            ModelProviderConfig modelConfig = modelRouterService.resolveConfig(request.getModelConfigId());
            ChatSession session = ensureSession(request, modelConfig);

            // 记录用户消息
            ChatMessage userMsg = ChatMessage.builder()
                    .sessionId(session.getId())
                    .role(MessageRole.USER.name())
                    .content(request.getQuery())
                    .build();
            messageMapper.insert(userMsg);
            sessionMapper.touchUpdatedAt(session.getId());

            // 创建 AgentExecution 执行记录
            AgentExecution execution = AgentExecution.builder()
                    .sessionId(session.getId())
                    .userQuery(request.getQuery())
                    .state(AgentState.IDLE.name())
                    .modelName(modelConfig.getName() + " (" + modelConfig.getChatModel() + ")")
                    .iterationCount(0)
                    .totalDurationMs(0L)
                    .build();
            executionMapper.insert(execution);

            ctx = new AgentContext(
                    session.getId(),
                    execution.getId(),
                    request.getQuery(),
                    modelConfig,
                    Boolean.TRUE.equals(request.getEnableRag()),
                    Boolean.TRUE.equals(request.getEnableTools()),
                    request.getTopK() != null ? request.getTopK() : properties.getAgent().getDefaultTopK(),
                    SearchMode.fromString(request.getSearchMode()),
                    properties.getAgent().getMaxIterations()
            );

            // 推送会话初始化事件
            publisher.publish(AgentEvent.builder()
                    .type("session")
                    .sessionId(session.getId())
                    .executionId(execution.getId())
                    .title(session.getTitle())
                    .meta(Map.of(
                            "modelName", modelConfig.getName(),
                            "chatModel", modelConfig.getChatModel(),
                            "demoMode", !modelRouterService.isLiveLlmAvailable(modelConfig)
                    ))
                    .build());

            // ==================== PHASE 1: PLANNING ====================
            transitionState(ctx, AgentState.PLANNING, null, publisher);
            long planStart = System.currentTimeMillis();
            List<AgentPlanStep> plan = agentPlanner.createPlan(
                    ctx.getUserQuery(), modelConfig, ctx.isEnableRag(), ctx.isEnableTools());
            ctx.setPlan(plan);
            long planMs = System.currentTimeMillis() - planStart;

            String planJson = objectMapper.writeValueAsString(plan);
            executionMapper.updateStateAndPlan(ctx.getExecutionId(), AgentState.PLANNING.name(), planJson);
            int planStepIdx = persistStep(ctx, StepType.PLAN, "制定多步执行计划", null, ctx.getUserQuery(), planJson, planMs);
            publisher.publish(AgentEvent.builder()
                    .type("plan")
                    .sessionId(ctx.getSessionId())
                    .executionId(ctx.getExecutionId())
                    .state(AgentState.PLANNING.name())
                    .stepIndex(planStepIdx)
                    .title("任务规划完成（共 " + plan.size() + " 步）")
                    .data(plan)
                    .durationMs(planMs)
                    .build());

            // ==================== PHASE 2: EXECUTING & OBSERVING LOOP ====================
            for (AgentPlanStep plannedStep : plan) {
                if ("SYNTHESIZE".equalsIgnoreCase(plannedStep.getActionType())) {
                    continue;
                }
                if (ctx.getIterationCount() >= ctx.getMaxIterations()) {
                    recordObservation(ctx, "已达到最大循环步数上限 (" + ctx.getMaxIterations() + ")，停止额外调用并进入综合生成阶段。", publisher);
                    break;
                }
                ctx.setIterationCount(ctx.getIterationCount() + 1);
                transitionState(ctx, AgentState.EXECUTING, null, publisher);

                if ("RAG_SEARCH".equalsIgnoreCase(plannedStep.getActionType()) && ctx.isEnableRag()) {
                    executeRagStep(ctx, plannedStep, publisher);
                } else if ("TOOL_CALL".equalsIgnoreCase(plannedStep.getActionType()) && ctx.isEnableTools()) {
                    executeToolStep(ctx, plannedStep, publisher);
                }

                transitionState(ctx, AgentState.OBSERVING, null, publisher);
            }

            // ==================== PHASE 3: SYNTHESIZING (Streaming SSE) ====================
            transitionState(ctx, AgentState.SYNTHESIZING, null, publisher);
            String finalAnswer;
            long synthStart = System.currentTimeMillis();

            if (modelRouterService.isLiveLlmAvailable(modelConfig)) {
                finalAnswer = streamWithSpringAi(ctx, session, publisher);
            } else {
                finalAnswer = streamWithDemoEngine(ctx, session, publisher);
            }

            long synthMs = System.currentTimeMillis() - synthStart;
            persistStep(ctx, StepType.FINAL_ANSWER, "流式生成最终回答", null,
                    "ragHits=" + ctx.getRagHits().size() + ", observations=" + ctx.getObservations().size(),
                    finalAnswer, synthMs);

            // 持久化助手回复消息与元信息（引用片段 + 模型名）
            Map<String, Object> msgMeta = new LinkedHashMap<>();
            msgMeta.put("modelName", modelConfig.getName());
            msgMeta.put("chatModel", modelConfig.getChatModel());
            msgMeta.put("demoMode", !modelRouterService.isLiveLlmAvailable(modelConfig));
            msgMeta.put("ragHits", ctx.getRagHits());
            msgMeta.put("durationMs", ctx.elapsedMs());

            ChatMessage assistantMsg = ChatMessage.builder()
                    .sessionId(ctx.getSessionId())
                    .role(MessageRole.ASSISTANT.name())
                    .content(finalAnswer)
                    .executionId(ctx.getExecutionId())
                    .metadataJson(objectMapper.writeValueAsString(msgMeta))
                    .build();
            messageMapper.insert(assistantMsg);
            sessionMapper.touchUpdatedAt(ctx.getSessionId());

            // ==================== PHASE 4: COMPLETED ====================
            ctx.setState(AgentState.COMPLETED);
            executionMapper.completeExecution(
                    ctx.getExecutionId(),
                    AgentState.COMPLETED.name(),
                    ctx.getIterationCount(),
                    ctx.elapsedMs(),
                    null
            );

            publisher.publish(AgentEvent.builder()
                    .type("done")
                    .sessionId(ctx.getSessionId())
                    .executionId(ctx.getExecutionId())
                    .state(AgentState.COMPLETED.name())
                    .durationMs(ctx.elapsedMs())
                    .meta(Map.of(
                            "messageId", assistantMsg.getId(),
                            "iterations", ctx.getIterationCount(),
                            "ragHitCount", ctx.getRagHits().size()
                    ))
                    .build());
            publisher.complete();

        } catch (Exception ex) {
            log.error("Agent execution failed", ex);
            if (ctx != null) {
                executionMapper.completeExecution(
                        ctx.getExecutionId(),
                        AgentState.FAILED.name(),
                        ctx.getIterationCount(),
                        ctx.elapsedMs(),
                        ex.getMessage()
                );
                persistStep(ctx, StepType.ERROR, "执行异常中断", null, ctx.getUserQuery(), ex.getMessage(), 0L);
                publisher.publish(AgentEvent.builder()
                        .type("error")
                        .sessionId(ctx.getSessionId())
                        .executionId(ctx.getExecutionId())
                        .state(AgentState.FAILED.name())
                        .content("Agent 执行失败: " + ex.getMessage())
                        .build());
            } else {
                publisher.publish(AgentEvent.builder()
                        .type("error")
                        .content("初始化 Agent 会话失败: " + ex.getMessage())
                        .build());
            }
            publisher.complete();
        }
    }

    private void executeRagStep(AgentContext ctx, AgentPlanStep step, SseEventPublisher publisher) throws Exception {
        long start = System.currentTimeMillis();
        String query = (step.getToolArgs() != null && step.getToolArgs().get("query") != null)
                ? String.valueOf(step.getToolArgs().get("query"))
                : ctx.getUserQuery();

        List<RagHit> hits = knowledgeBaseService.search(
                query, ctx.getTopK(), properties.getAgent().getMinSimilarity(), ctx.getSearchMode());
        ctx.setRagHits(hits);
        long elapsed = System.currentTimeMillis() - start;

        long bothCount = hits.stream().filter(h -> "BOTH".equals(h.getMatchSource())).count();
        String summary = hits.isEmpty()
                ? "未命中达到阈值的知识片段（模式: " + ctx.getSearchMode() + "）"
                : String.format("[%s] 命中 %d 条片段（双路共振 %d 条，最高综合分 %.1f%%）",
                ctx.getSearchMode(), hits.size(), bothCount, hits.get(0).getSimilarity() * 100);

        int idx = persistStep(ctx, StepType.RAG_SEARCH, step.getGoal(), "knowledge_search",
                objectMapper.writeValueAsString(Map.of(
                        "query", query,
                        "topK", ctx.getTopK(),
                        "searchMode", ctx.getSearchMode().name()
                )),
                objectMapper.writeValueAsString(hits), elapsed);

        publisher.publish(AgentEvent.builder()
                .type("rag_hits")
                .sessionId(ctx.getSessionId())
                .executionId(ctx.getExecutionId())
                .state(AgentState.EXECUTING.name())
                .stepIndex(idx)
                .toolName("knowledge_search")
                .title(summary)
                .data(hits)
                .durationMs(elapsed)
                .build());

        if (!hits.isEmpty()) {
            ctx.getObservations().add("【RAG 知识检索结果】" + summary);
        }
    }

    private void executeToolStep(AgentContext ctx, AgentPlanStep step, SseEventPublisher publisher) throws Exception {
        String toolName = step.getToolName();
        if (toolName == null || toolName.isBlank()) {
            return;
        }
        Map<String, Object> args = step.getToolArgs() != null ? step.getToolArgs() : Map.of();
        String argsJson = objectMapper.writeValueAsString(args);

        int callIdx = ctx.nextStepIndex();
        publisher.publish(AgentEvent.builder()
                .type("tool_call")
                .sessionId(ctx.getSessionId())
                .executionId(ctx.getExecutionId())
                .state(AgentState.EXECUTING.name())
                .stepIndex(callIdx)
                .toolName(toolName)
                .title("调用工具: " + toolName)
                .content(step.getGoal())
                .data(args)
                .build());

        long start = System.currentTimeMillis();
        String output = toolRegistry.invoke(toolName, args);
        long elapsed = System.currentTimeMillis() - start;

        AgentStep dbStep = AgentStep.builder()
                .executionId(ctx.getExecutionId())
                .stepIndex(callIdx)
                .stepType(StepType.TOOL_CALL.name())
                .state(AgentState.EXECUTING.name())
                .title("工具调用: " + toolName)
                .toolName(toolName)
                .inputPayload(argsJson)
                .outputPayload(output)
                .durationMs(elapsed)
                .build();
        stepMapper.insert(dbStep);

        publisher.publish(AgentEvent.builder()
                .type("tool_result")
                .sessionId(ctx.getSessionId())
                .executionId(ctx.getExecutionId())
                .state(AgentState.OBSERVING.name())
                .stepIndex(callIdx)
                .toolName(toolName)
                .title("工具返回: " + toolName)
                .content(output)
                .durationMs(elapsed)
                .build());

        ctx.getObservations().add("【工具 " + toolName + " 输出】\n" + output);
    }

    private String streamWithSpringAi(AgentContext ctx, ChatSession session, SseEventPublisher publisher) {
        ChatClient chatClient = modelRouterService.createChatClient(ctx.getModelConfig());

        StringBuilder systemPrompt = new StringBuilder();
        systemPrompt.append("你是 NexusFlow Agent，一个具备任务规划、外部工具调用和 RAG 知识库检索能力的企业级智能体。\n");
        systemPrompt.append("回答要求：逻辑清晰、使用规范 Markdown；若参考了知识库片段请明确标注出处（如 [文档名 #片段序号]）；若使用了工具结果请直接引用精确结论。\n");
        if (session.getSystemPrompt() != null && !session.getSystemPrompt().isBlank()) {
            systemPrompt.append("\n用户自定义系统提示词：\n").append(session.getSystemPrompt()).append("\n");
        }
        if (!ctx.getRagHits().isEmpty()) {
            systemPrompt.append("\n### 已检索到的 pgvector 知识库片段（RAG Context）：\n");
            for (int i = 0; i < ctx.getRagHits().size(); i++) {
                RagHit h = ctx.getRagHits().get(i);
                systemPrompt.append(String.format("[%d] 来源: %s (片段#%d, 相似度 %.2f%%)\n%s\n\n",
                        i + 1, h.getFilename(), h.getChunkIndex() + 1, h.getSimilarity() * 100, h.getContent()));
            }
        }
        if (!ctx.getObservations().isEmpty()) {
            systemPrompt.append("\n### 已完成的工具观测结果：\n");
            for (String obs : ctx.getObservations()) {
                systemPrompt.append(obs).append("\n\n");
            }
        }

        // 加载多轮对话历史上下文窗口（不含刚刚插入的当前 user 消息）
        List<ChatMessage> recent = messageMapper.findRecentBySessionId(
                ctx.getSessionId(), properties.getAgent().getHistoryWindowSize() + 1);
        List<Message> historyMessages = new ArrayList<>();
        for (int i = 0; i < recent.size() - 1; i++) {
            ChatMessage m = recent.get(i);
            if (MessageRole.USER.name().equalsIgnoreCase(m.getRole())) {
                historyMessages.add(new UserMessage(m.getContent()));
            } else if (MessageRole.ASSISTANT.name().equalsIgnoreCase(m.getRole())) {
                historyMessages.add(new AssistantMessage(m.getContent()));
            }
        }

        var promptSpec = chatClient.prompt()
                .system(systemPrompt.toString())
                .messages(historyMessages)
                .user(ctx.getUserQuery());

        // 绑定 Spring AI 原生 @Tool 工具桥接器，支持模型在推理中按需自主多轮调用外部工具
        if (ctx.isEnableTools()) {
            SpringAiToolBridge toolBridge = new SpringAiToolBridge(toolRegistry, (toolName, args, result, durationMs) -> {
                try {
                    int idx = persistStep(ctx, StepType.TOOL_CALL, "Spring AI 模型自主调用工具: " + toolName,
                            toolName, objectMapper.writeValueAsString(args), result, durationMs);
                    publisher.publish(AgentEvent.builder()
                            .type("tool_call")
                            .sessionId(ctx.getSessionId())
                            .executionId(ctx.getExecutionId())
                            .state(AgentState.EXECUTING.name())
                            .stepIndex(idx)
                            .toolName(toolName)
                            .title("Spring AI Tool Calling: " + toolName)
                            .data(args)
                            .build());
                    publisher.publish(AgentEvent.builder()
                            .type("tool_result")
                            .sessionId(ctx.getSessionId())
                            .executionId(ctx.getExecutionId())
                            .state(AgentState.OBSERVING.name())
                            .stepIndex(idx)
                            .toolName(toolName)
                            .title("工具返回: " + toolName)
                            .content(result)
                            .durationMs(durationMs)
                            .build());
                } catch (Exception e) {
                    log.warn("Failed to record Spring AI tool callback step: {}", e.getMessage());
                }
            });
            promptSpec = promptSpec.tools(toolBridge);
        }

        StringBuilder fullAnswer = new StringBuilder();
        promptSpec.stream().content().toStream().forEach(chunk -> {
            if (chunk != null && !chunk.isEmpty()) {
                fullAnswer.append(chunk);
                publisher.publish(AgentEvent.builder()
                        .type("token")
                        .sessionId(ctx.getSessionId())
                        .executionId(ctx.getExecutionId())
                        .state(AgentState.SYNTHESIZING.name())
                        .content(chunk)
                        .build());
            }
        });
        return fullAnswer.toString();
    }

    /**
     * 免 Key 演示合成引擎：
     * 完整复用真实的任务规划、pgvector RAG 召回、ToolRegistry 工具执行与多轮上下文，并以 SSE 流式逐片推送最终回答。
     */
    private String streamWithDemoEngine(AgentContext ctx, ChatSession session, SseEventPublisher publisher) {
        StringBuilder answer = new StringBuilder();
        answer.append("已完成对您问题的 **规划 → 检索/工具执行 → 综合归纳** 闭环分析：\n\n");

        boolean hasToolObs = ctx.getObservations().stream().anyMatch(o -> o.startsWith("【工具 "));
        if (hasToolObs) {
            answer.append("### 1. 外部工具执行结果\n");
            for (String obs : ctx.getObservations()) {
                if (obs.startsWith("【工具 ")) {
                    answer.append("- ").append(obs.replace("\n", "\n  ")).append("\n");
                }
            }
            answer.append("\n");
        }

        if (!ctx.getRagHits().isEmpty()) {
            answer.append(hasToolObs ? "### 2. RAG 向量知识库检索依据（PostgreSQL + pgvector）\n"
                    : "### 1. RAG 向量知识库检索依据（PostgreSQL + pgvector）\n");
            for (int i = 0; i < ctx.getRagHits().size(); i++) {
                RagHit hit = ctx.getRagHits().get(i);
                answer.append(String.format("> **[引用 %d]** `%s` · 片段 #%d（余弦相似度 `%.1f%%`）\n> %s\n\n",
                        i + 1,
                        hit.getFilename(),
                        hit.getChunkIndex() + 1,
                        hit.getSimilarity() * 100,
                        hit.getContent().replace("\n", "\n> ")));
            }
            answer.append("### 综合结论\n");
            answer.append("结合上述来自 **pgvector** 向量库召回的 ").append(ctx.getRagHits().size())
                    .append(" 条高相关片段，针对「").append(ctx.getUserQuery()).append("」的核心要点已提取并引用如上。");
        } else if (!hasToolObs) {
            answer.append("本次在 `pgvector` 知识库中未检索到直接匹配的文档片段，且未触发特定计算/时间/网页探测工具。\n\n");
            answer.append("您可以尝试：\n");
            answer.append("1. 询问知识库相关问题，例如：**「NexusFlow Agent 的状态机和 RAG 检索流程是如何设计的？」**\n");
            answer.append("2. 触发多工具协同，例如：**「帮我计算 (1280 * 0.85) + 320 / 4，并告诉我今天是几号以及7天后的日期」**\n");
            answer.append("3. 在左侧 **知识库管理** 上传自己的 `.md` / `.txt` / `.pdf` 文档，立即进行向量切片与 RAG 问答。\n");
        }

        List<ChatMessage> history = messageMapper.findBySessionId(ctx.getSessionId());
        if (history.size() > 2) {
            answer.append("\n\n*(多轮对话上下文已联动：当前会话累计 ").append(history.size()).append(" 条历史消息)*");
        }

        answer.append("\n\n---\n*当前运行于 **NexusFlow Demo 演示引擎**（所有 pgvector 检索、Tool Calling 与 MyBatis 持久化均为真实执行）；如需接入 DeepSeek / 通义千问 / OpenAI 真实大模型生成，可在左侧「模型配置」填入 API Key 一键切换。*");

        String text = answer.toString();
        int step = 8;
        for (int i = 0; i < text.length(); i += step) {
            String piece = text.substring(i, Math.min(i + step, text.length()));
            publisher.publish(AgentEvent.builder()
                    .type("token")
                    .sessionId(ctx.getSessionId())
                    .executionId(ctx.getExecutionId())
                    .state(AgentState.SYNTHESIZING.name())
                    .content(piece)
                    .build());
            try {
                Thread.sleep(16);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return text;
    }

    private void transitionState(AgentContext ctx, AgentState nextState, String planJson, SseEventPublisher publisher) {
        ctx.setState(nextState);
        executionMapper.updateStateAndPlan(ctx.getExecutionId(), nextState.name(), planJson);
        publisher.publish(AgentEvent.builder()
                .type("state")
                .sessionId(ctx.getSessionId())
                .executionId(ctx.getExecutionId())
                .state(nextState.name())
                .title(stateLabel(nextState))
                .build());
    }

    private void recordObservation(AgentContext ctx, String text, SseEventPublisher publisher) {
        int idx = persistStep(ctx, StepType.OBSERVATION, "循环观察与状态检查", null, null, text, 0L);
        publisher.publish(AgentEvent.builder()
                .type("thought")
                .sessionId(ctx.getSessionId())
                .executionId(ctx.getExecutionId())
                .state(AgentState.OBSERVING.name())
                .stepIndex(idx)
                .title("状态观察")
                .content(text)
                .build());
    }

    private int persistStep(AgentContext ctx,
                            StepType type,
                            String title,
                            String toolName,
                            String inputPayload,
                            String outputPayload,
                            long durationMs) {
        int idx = ctx.nextStepIndex();
        AgentStep step = AgentStep.builder()
                .executionId(ctx.getExecutionId())
                .stepIndex(idx)
                .stepType(type.name())
                .state(ctx.getState().name())
                .title(title)
                .toolName(toolName)
                .inputPayload(inputPayload)
                .outputPayload(outputPayload)
                .durationMs(durationMs)
                .build();
        stepMapper.insert(step);
        return idx;
    }

    private ChatSession ensureSession(ChatStreamRequest request, ModelProviderConfig modelConfig) {
        if (request.getSessionId() != null) {
            ChatSession existing = sessionMapper.findById(request.getSessionId());
            if (existing != null) {
                if ("新对话".equals(existing.getTitle()) || "New Chat".equals(existing.getTitle())) {
                    String autoTitle = buildAutoTitle(request.getQuery());
                    sessionMapper.updateTitle(existing.getId(), autoTitle);
                    existing.setTitle(autoTitle);
                }
                return existing;
            }
        }
        ChatSession created = ChatSession.builder()
                .title(buildAutoTitle(request.getQuery()))
                .modelConfigId(modelConfig.getId())
                .build();
        sessionMapper.insert(created);
        return created;
    }

    private String buildAutoTitle(String query) {
        String clean = query.replaceAll("\\s+", " ").trim();
        return clean.length() > 28 ? clean.substring(0, 28) + "..." : clean;
    }

    private String stateLabel(AgentState state) {
        return switch (state) {
            case IDLE -> "初始化任务";
            case PLANNING -> "任务规划中 (PLANNING)";
            case EXECUTING -> "执行工具与检索 (EXECUTING)";
            case OBSERVING -> "观察与结果校验 (OBSERVING)";
            case SYNTHESIZING -> "综合推理流式输出 (SYNTHESIZING)";
            case COMPLETED -> "执行完成 (COMPLETED)";
            case FAILED -> "执行失败 (FAILED)";
        };
    }
}
