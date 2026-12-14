package com.nexusflow.agent.controller;

import com.nexusflow.agent.domain.dto.ApiResponse;
import com.nexusflow.agent.domain.dto.CreateSessionRequest;
import com.nexusflow.agent.domain.entity.AgentExecution;
import com.nexusflow.agent.domain.entity.ChatMessage;
import com.nexusflow.agent.domain.entity.ChatSession;
import com.nexusflow.agent.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "2. 多轮对话会话管理", description = "管理聊天会话、历史消息上下文窗口与关联执行记录")
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @Operation(summary = "获取全部会话列表")
    @GetMapping
    public ApiResponse<List<ChatSession>> list() {
        return ApiResponse.ok(sessionService.listSessions());
    }

    @Operation(summary = "新建多轮对话会话")
    @PostMapping
    public ApiResponse<ChatSession> create(@RequestBody(required = false) CreateSessionRequest req) {
        return ApiResponse.ok(sessionService.createSession(req));
    }

    @Operation(summary = "获取指定会话的完整消息记录")
    @GetMapping("/{id}/messages")
    public ApiResponse<List<ChatMessage>> messages(@PathVariable Long id) {
        return ApiResponse.ok(sessionService.getMessages(id));
    }

    @Operation(summary = "获取指定会话的 Agent 执行历史")
    @GetMapping("/{id}/executions")
    public ApiResponse<List<AgentExecution>> executions(@PathVariable Long id) {
        return ApiResponse.ok(sessionService.listExecutions(id));
    }

    @Operation(summary = "删除会话及关联消息")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        sessionService.deleteSession(id);
        return ApiResponse.ok("会话已删除", null);
    }
}
