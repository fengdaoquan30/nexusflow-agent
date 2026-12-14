package com.nexusflow.agent.engine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.llm.ModelRouterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 任务规划器（Task Planner）：
 * 负责将复杂用户问题拆解为结构化、可执行的有序子步骤（RAG 检索 / 外部工具调用 / 综合归纳）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentPlanner {

    private static final Pattern MATH_PATTERN = Pattern.compile(
            "(\\(\\s*[0-9.+\\-*/×÷^()\\s]+\\)(?:\\s*[+\\-*/×÷^]\\s*[0-9.+\\-*/×÷^()\\s]+)*|[0-9]+(?:\\.[0-9]+)?\\s*[+\\-*/×÷^]\\s*[0-9()\\s.+\\-*/×÷^]+|sqrt\\([^)]+\\))"
    );
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s\\u4e00-\\u9fa5]+");
    private static final Pattern DAYS_OFFSET_PATTERN = Pattern.compile("(\\d+)\\s*天([后前])");

    private final ModelRouterService modelRouterService;
    private final ObjectMapper objectMapper;

    public List<AgentPlanStep> createPlan(String userQuery,
                                          ModelProviderConfig config,
                                          boolean enableRag,
                                          boolean enableTools) {
        if (modelRouterService.isLiveLlmAvailable(config)) {
            try {
                List<AgentPlanStep> llmPlan = planWithLlm(userQuery, config, enableRag, enableTools);
                if (!llmPlan.isEmpty()) {
                    return llmPlan;
                }
            } catch (Exception ex) {
                log.warn("LLM planning failed, fallback to heuristic planner: {}", ex.getMessage());
            }
        }
        return heuristicPlan(userQuery, enableRag, enableTools);
    }

    private List<AgentPlanStep> planWithLlm(String userQuery,
                                            ModelProviderConfig config,
                                            boolean enableRag,
                                            boolean enableTools) throws Exception {
        ChatClient client = modelRouterService.createChatClient(config);
        String prompt = """
                你是 NexusFlow Agent 任务规划器。请根据用户问题拆解出 2~4 个简洁的执行步骤，仅输出 JSON 数组，不要包含 Markdown 代码块或其它文字。
                每个元素字段：stepNo(整数), goal(步骤描述), actionType(取值: RAG_SEARCH / TOOL_CALL / SYNTHESIZE), toolName(可选: knowledge_search / calculator / datetime_tool / http_inspect), toolArgs(对象或null)。
                当前能力开关：enableRag=%s, enableTools=%s。
                用户问题：%s
                """.formatted(enableRag, enableTools, userQuery);

        String raw = client.prompt().user(prompt).call().content();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String cleaned = extractJsonArray(raw);
        List<AgentPlanStep> steps = objectMapper.readValue(cleaned, new TypeReference<>() {});
        return steps.stream().limit(5).toList();
    }

    private List<AgentPlanStep> heuristicPlan(String userQuery, boolean enableRag, boolean enableTools) {
        List<AgentPlanStep> steps = new ArrayList<>();
        int stepNo = 1;

        if (enableRag) {
            steps.add(AgentPlanStep.builder()
                    .stepNo(stepNo++)
                    .goal("检索 pgvector 向量知识库，召回与问题相关的业务文档与技术依据")
                    .actionType("RAG_SEARCH")
                    .toolName("knowledge_search")
                    .toolArgs(Map.of("query", userQuery))
                    .build());
        }

        if (enableTools) {
            Matcher mathMatcher = MATH_PATTERN.matcher(userQuery);
            if (mathMatcher.find()) {
                String expr = mathMatcher.group(1).trim();
                steps.add(AgentPlanStep.builder()
                        .stepNo(stepNo++)
                        .goal("调用 calculator 工具精确计算表达式: " + expr)
                        .actionType("TOOL_CALL")
                        .toolName("calculator")
                        .toolArgs(Map.of("expression", expr))
                        .build());
            }

            if (containsAny(userQuery, "时间", "几点", "今天", "日期", "星期", "天后", "天前", "时区", "UTC", "date", "time")) {
                Map<String, Object> args = new LinkedHashMap<>();
                args.put("timezone", userQuery.toUpperCase().contains("UTC") ? "UTC" : "Asia/Shanghai");
                Matcher offsetMatcher = DAYS_OFFSET_PATTERN.matcher(userQuery);
                if (offsetMatcher.find()) {
                    int days = Integer.parseInt(offsetMatcher.group(1));
                    args.put("daysOffset", "前".equals(offsetMatcher.group(2)) ? -days : days);
                }
                steps.add(AgentPlanStep.builder()
                        .stepNo(stepNo++)
                        .goal("调用 datetime_tool 工具获取实时时间与日期推算结果")
                        .actionType("TOOL_CALL")
                        .toolName("datetime_tool")
                        .toolArgs(args)
                        .build());
            }

            Matcher urlMatcher = URL_PATTERN.matcher(userQuery);
            if (urlMatcher.find()) {
                String url = urlMatcher.group().replaceAll("[.,;!?，。；！？)）]+$", "");
                steps.add(AgentPlanStep.builder()
                        .stepNo(stepNo++)
                        .goal("调用 http_inspect 工具探测目标公网链接状态与页面标题")
                        .actionType("TOOL_CALL")
                        .toolName("http_inspect")
                        .toolArgs(Map.of("url", url))
                        .build());
            }
        }

        steps.add(AgentPlanStep.builder()
                .stepNo(stepNo)
                .goal("综合多轮会话上下文、RAG 知识引用与工具执行结果，流式生成结构化回答")
                .actionType("SYNTHESIZE")
                .build());

        return steps;
    }

    private boolean containsAny(String text, String... keywords) {
        String lower = text.toLowerCase();
        for (String kw : keywords) {
            if (lower.contains(kw.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private String extractJsonArray(String raw) {
        int start = raw.indexOf('[');
        int end = raw.lastIndexOf(']');
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1);
        }
        return raw.trim();
    }
}
