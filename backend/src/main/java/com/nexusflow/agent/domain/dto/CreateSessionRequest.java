package com.nexusflow.agent.domain.dto;

import lombok.Data;

@Data
public class CreateSessionRequest {
    private String title;
    private Long modelConfigId;
    private String systemPrompt;
}
