package com.reasonix.agent.controller;

import com.reasonix.agent.domain.dto.ApiResponse;
import com.reasonix.agent.domain.dto.ChatStreamRequest;
import com.reasonix.agent.engine.AgentLoopOrchestrator;
import com.reasonix.agent.service.SessionService;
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

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentChatController {

    private final AgentLoopOrchestrator orchestrator;
    private final SessionService sessionService;

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@Valid @RequestBody ChatStreamRequest request) {
        return orchestrator.executeStream(request);
    }

    @GetMapping("/executions/{executionId}")
    public ApiResponse<Map<String, Object>> getExecutionDetail(@PathVariable Long executionId) {
        return ApiResponse.ok(sessionService.getExecutionDetail(executionId));
    }
}
