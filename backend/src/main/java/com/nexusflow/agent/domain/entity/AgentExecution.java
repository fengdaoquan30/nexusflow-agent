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
public class AgentExecution {
    private Long id;
    private Long sessionId;
    private String userQuery;
    private String state;
    private String planJson;
    private String modelName;
    private Integer iterationCount;
    private Long totalDurationMs;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
