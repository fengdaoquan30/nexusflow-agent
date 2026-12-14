package com.nexusflow.agent.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentStep {
    private Long id;
    private Long executionId;
    private Integer stepIndex;
    private String stepType;
    private String state;
    private String title;
    private String toolName;
    private String inputPayload;
    private String outputPayload;
    private Long durationMs;
    private LocalDateTime createdAt;
}
