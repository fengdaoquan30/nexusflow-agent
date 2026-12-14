package com.nexusflow.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * SSE 推送事件结构
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentEvent {
    /**
     * 事件类型：session, state, plan, thought, rag_hits, tool_call, tool_result, token, done, error
     */
    private String type;
    private Long sessionId;
    private Long executionId;
    private String state;
    private Integer stepIndex;
    private String title;
    private String content;
    private String toolName;
    private Object data;
    private Long durationMs;
    private Map<String, Object> meta;
}
