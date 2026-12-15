package com.nexusflow.agent.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RagSearchRequest {
    @NotBlank(message = "检索文本不能为空")
    private String query;
    private Integer topK = 4;
    private Double minSimilarity = 0.08;
    /**
     * 检索模式：HYBRID（默认）| VECTOR | KEYWORD
     */
    private String searchMode = "HYBRID";
}
