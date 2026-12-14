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
public class ModelProviderConfig {
    private Long id;
    private String name;
    private String provider;
    private String baseUrl;
    private String apiKey;
    private String chatModel;
    private String embeddingModel;
    private Double temperature;
    private Integer maxTokens;
    private Boolean isDefault;
    private Boolean demoMode;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
