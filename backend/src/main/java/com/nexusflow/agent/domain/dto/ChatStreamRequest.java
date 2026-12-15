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
    /**
     * RAG 检索模式：HYBRID（混合+RRF）| VECTOR（纯向量）| KEYWORD（纯关键词）
     */
    private String searchMode = "HYBRID";
}
