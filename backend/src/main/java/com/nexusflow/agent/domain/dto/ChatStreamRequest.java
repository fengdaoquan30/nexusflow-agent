package com.nexusflow.agent.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChatStreamRequest {
    private Long sessionId;

    @NotBlank(message = "问题不能为空")
    private String query;

    private Long modelConfigId;
    private Boolean enableRag = true;
    private Boolean enableTools = true;
    private Integer topK = 4;
}
