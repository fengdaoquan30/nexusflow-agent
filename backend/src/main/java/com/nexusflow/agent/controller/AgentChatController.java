package com.nexusflow.agent.controller;

import com.nexusflow.agent.domain.dto.ApiResponse;
import com.nexusflow.agent.domain.dto.ChatStreamRequest;
import com.nexusflow.agent.engine.AgentLoopOrchestrator;
import com.nexusflow.agent.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@Tag(name = "1. Agent 流式执行引擎", description = "Plan-and-Execute 状态机循环执行、SSE 实时流式推送与执行轨迹审计")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentChatController {

    private final AgentLoopOrchestrator orchestrator;
    private final SessionService sessionService;

    @Operation(summary = "发起 Agent SSE 流式对话", description = "实时推送 session / state / plan / rag_hits / tool_call / tool_result / token / done 事件流")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@Valid @RequestBody ChatStreamRequest request) {
        return orchestrator.executeStream(request);
    }

    @Operation(summary = "查询单次执行全链路审计轨迹", description = "返回 agent_executions 主记录及按步骤排序的 agent_steps 执行明细")
    @GetMapping("/executions/{executionId}")
    public ApiResponse<Map<String, Object>> getExecutionDetail(@PathVariable Long executionId) {
        return ApiResponse.ok(sessionService.getExecutionDetail(executionId));
    }
}
