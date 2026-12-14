package com.nexusflow.agent.service;

import com.nexusflow.agent.domain.dto.ModelConfigRequest;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.mapper.ModelProviderConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ModelConfigService {

    private final ModelProviderConfigMapper mapper;

    public List<ModelProviderConfig> listAll() {
        return mapper.findAll().stream().map(this::maskSecret).toList();
    }

    @Transactional
    public ModelProviderConfig create(ModelConfigRequest req) {
        if (Boolean.TRUE.equals(req.getIsDefault())) {
            mapper.clearDefault();
        }
        ModelProviderConfig entity = ModelProviderConfig.builder()
                .name(req.getName().trim())
                .provider(req.getProvider().trim().toUpperCase())
                .baseUrl(req.getBaseUrl().trim())
                .apiKey(req.getApiKey() != null ? req.getApiKey().trim() : "")
                .chatModel(req.getChatModel().trim())
                .embeddingModel(req.getEmbeddingModel() != null ? req.getEmbeddingModel().trim() : "")
                .temperature(req.getTemperature() != null ? req.getTemperature() : 0.3)
                .maxTokens(req.getMaxTokens() != null ? req.getMaxTokens() : 2048)
                .isDefault(Boolean.TRUE.equals(req.getIsDefault()))
                .demoMode(Boolean.TRUE.equals(req.getDemoMode()))
                .enabled(req.getEnabled() == null || req.getEnabled())
                .build();
        mapper.insert(entity);
        return maskSecret(mapper.findById(entity.getId()));
    }

    @Transactional
    public ModelProviderConfig update(Long id, ModelConfigRequest req) {
        ModelProviderConfig existing = mapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("模型配置不存在: id=" + id);
        }
        if (Boolean.TRUE.equals(req.getIsDefault())) {
            mapper.clearDefault();
        }
        // 如果前端未重新填写密钥（传入空或脱敏掩码），保留原密钥
        String nextApiKey = existing.getApiKey();
        if (req.getApiKey() != null && !req.getApiKey().isBlank() && !req.getApiKey().contains("****")) {
            nextApiKey = req.getApiKey().trim();
        }

        existing.setName(req.getName().trim());
        existing.setProvider(req.getProvider().trim().toUpperCase());
        existing.setBaseUrl(req.getBaseUrl().trim());
        existing.setApiKey(nextApiKey);
        existing.setChatModel(req.getChatModel().trim());
        existing.setEmbeddingModel(req.getEmbeddingModel() != null ? req.getEmbeddingModel().trim() : "");
        existing.setTemperature(req.getTemperature() != null ? req.getTemperature() : 0.3);
        existing.setMaxTokens(req.getMaxTokens() != null ? req.getMaxTokens() : 2048);
        existing.setIsDefault(Boolean.TRUE.equals(req.getIsDefault()));
        existing.setDemoMode(Boolean.TRUE.equals(req.getDemoMode()));
        existing.setEnabled(req.getEnabled() == null || req.getEnabled());

        mapper.update(existing);
        return maskSecret(mapper.findById(id));
    }

    @Transactional
    public void setDefault(Long id) {
        ModelProviderConfig existing = mapper.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("模型配置不存在: id=" + id);
        }
        mapper.clearDefault();
        mapper.setDefault(id);
    }

    @Transactional
    public void delete(Long id) {
        mapper.deleteById(id);
    }

    private ModelProviderConfig maskSecret(ModelProviderConfig src) {
        if (src == null) {
            return null;
        }
        ModelProviderConfig copy = ModelProviderConfig.builder()
                .id(src.getId())
                .name(src.getName())
                .provider(src.getProvider())
                .baseUrl(src.getBaseUrl())
                .apiKey(mask(src.getApiKey()))
                .chatModel(src.getChatModel())
                .embeddingModel(src.getEmbeddingModel())
                .temperature(src.getTemperature())
                .maxTokens(src.getMaxTokens())
                .isDefault(src.getIsDefault())
                .demoMode(src.getDemoMode())
                .enabled(src.getEnabled())
                .createdAt(src.getCreatedAt())
                .updatedAt(src.getUpdatedAt())
                .build();
        return copy;
    }

    private String mask(String key) {
        if (key == null || key.isBlank()) {
            return "";
        }
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }
}
