package com.nexusflow.agent.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ModelConfigRequest {
    @NotBlank(message = "配置名称不能为空")
    private String name;
    @NotBlank(message = "模型提供商不能为空")
    private String provider;
    @NotBlank(message = "Base URL 不能为空")
    private String baseUrl;
    private String apiKey;
    @NotBlank(message = "对话模型名称不能为空")
    private String chatModel;
    private String embeddingModel;
    private Double temperature = 0.3;
    private Integer maxTokens = 2048;
    private Boolean isDefault = false;
    private Boolean demoMode = false;
    private Boolean enabled = true;
}
