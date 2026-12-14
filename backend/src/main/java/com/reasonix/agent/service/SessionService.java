package com.reasonix.agent.service;

import com.reasonix.agent.domain.dto.CreateSessionRequest;
import com.reasonix.agent.domain.entity.AgentExecution;
import com.reasonix.agent.domain.entity.AgentStep;
import com.reasonix.agent.domain.entity.ChatMessage;
import com.reasonix.agent.domain.entity.ChatSession;
import com.reasonix.agent.mapper.AgentExecutionMapper;
import com.reasonix.agent.mapper.AgentStepMapper;
import com.reasonix.agent.mapper.ChatMessageMapper;
import com.reasonix.agent.mapper.ChatSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final AgentExecutionMapper executionMapper;
    private final AgentStepMapper stepMapper;

    public List<ChatSession> listSessions() {
        return sessionMapper.findAllOrderByUpdatedDesc();
    }

    public ChatSession createSession(CreateSessionRequest req) {
        String title = (req != null && req.getTitle() != null && !req.getTitle().isBlank())
                ? req.getTitle().trim()
                : "新对话";
        ChatSession session = ChatSession.builder()
                .title(title)
                .modelConfigId(req != null ? req.getModelConfigId() : null)
                .systemPrompt(req != null ? req.getSystemPrompt() : null)
                .build();
        sessionMapper.insert(session);
        return sessionMapper.findById(session.getId());
    }

    public List<ChatMessage> getMessages(Long sessionId) {
        return messageMapper.findBySessionId(sessionId);
    }

    public Map<String, Object> getExecutionDetail(Long executionId) {
        AgentExecution execution = executionMapper.findById(executionId);
        List<AgentStep> steps = stepMapper.findByExecutionId(executionId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("execution", execution);
        result.put("steps", steps);
        return result;
    }

    public List<AgentExecution> listExecutions(Long sessionId) {
        return executionMapper.findBySessionId(sessionId);
    }

    @Transactional
    public void deleteSession(Long sessionId) {
        sessionMapper.deleteById(sessionId);
    }
}
