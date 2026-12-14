package com.reasonix.agent.controller;

import com.reasonix.agent.domain.dto.ApiResponse;
import com.reasonix.agent.domain.dto.CreateSessionRequest;
import com.reasonix.agent.domain.entity.AgentExecution;
import com.reasonix.agent.domain.entity.ChatMessage;
import com.reasonix.agent.domain.entity.ChatSession;
import com.reasonix.agent.service.SessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @GetMapping
    public ApiResponse<List<ChatSession>> list() {
        return ApiResponse.ok(sessionService.listSessions());
    }

    @PostMapping
    public ApiResponse<ChatSession> create(@RequestBody(required = false) CreateSessionRequest req) {
        return ApiResponse.ok(sessionService.createSession(req));
    }

    @GetMapping("/{id}/messages")
    public ApiResponse<List<ChatMessage>> messages(@PathVariable Long id) {
        return ApiResponse.ok(sessionService.getMessages(id));
    }

    @GetMapping("/{id}/executions")
    public ApiResponse<List<AgentExecution>> executions(@PathVariable Long id) {
        return ApiResponse.ok(sessionService.listExecutions(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sessionService.deleteSession(id);
        return ApiResponse.ok("会话已删除", null);
    }
}
