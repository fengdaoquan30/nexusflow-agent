package com.nexusflow.agent.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.HashMap;
import java.util.Map;

/**
 * Spring AI @Tool 桥接适配器：
 * 将平台 ToolRegistry 的工具注册到 Spring AI ChatClient 原生 Function/Tool Calling 链路中，
 * 同时通过回调钩子将每一次模型自主触发的工具调用与观测结果实时同步至 SSE 流与数据库审计表。
 */
public class SpringAiToolBridge {

    @FunctionalInterface
    public interface ToolExecutionListener {
        void onToolExecuted(String toolName, Map<String, Object> args, String result, long durationMs);
    }

    private final ToolRegistry toolRegistry;
    private final ToolExecutionListener listener;

    public SpringAiToolBridge(ToolRegistry toolRegistry, ToolExecutionListener listener) {
        this.toolRegistry = toolRegistry;
        this.listener = listener;
    }

    @Tool(name = "knowledge_search", description = "检索 pgvector 向量知识库中与问题最相关的文档片段，获取权威事实依据")
    public String knowledgeSearch(
            @ToolParam(description = "要检索的关键词或问题") String query,
            @ToolParam(description = "返回的片段数，默认 4", required = false) Integer topK) {
        Map<String, Object> args = new HashMap<>();
        args.put("query", query);
        args.put("topK", topK != null ? topK : 4);
        return executeWithHook("knowledge_search", args);
    }

    @Tool(name = "calculator", description = "计算精确的数学表达式，如 (1280 * 0.85) + 320 / 4 或 sqrt(144)")
    public String calculator(
            @ToolParam(description = "待计算的数学表达式") String expression) {
        Map<String, Object> args = Map.of("expression", expression);
        return executeWithHook("calculator", args);
    }

    @Tool(name = "datetime_tool", description = "获取当前日期时间、星期几、时间戳，支持时区与天数偏移计算")
    public String dateTime(
            @ToolParam(description = "时区名称，如 Asia/Shanghai 或 UTC", required = false) String timezone,
            @ToolParam(description = "天数偏移量，如 7 或 -3", required = false) Integer daysOffset) {
        Map<String, Object> args = new HashMap<>();
        if (timezone != null) {
            args.put("timezone", timezone);
        }
        if (daysOffset != null) {
            args.put("daysOffset", daysOffset);
        }
        return executeWithHook("datetime_tool", args);
    }

    @Tool(name = "http_inspect", description = "安全探测公网 URL 的 HTTP 状态码、响应耗时与页面标题")
    public String httpInspect(
            @ToolParam(description = "公网 http/https URL") String url) {
        Map<String, Object> args = Map.of("url", url);
        return executeWithHook("http_inspect", args);
    }

    private String executeWithHook(String toolName, Map<String, Object> args) {
        long start = System.currentTimeMillis();
        String result = toolRegistry.invoke(toolName, args);
        long elapsed = System.currentTimeMillis() - start;
        if (listener != null) {
            listener.onToolExecuted(toolName, args, result, elapsed);
        }
        return result;
    }
}
