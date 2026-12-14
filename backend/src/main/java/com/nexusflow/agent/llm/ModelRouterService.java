package com.nexusflow.agent.llm;

import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.mapper.ModelProviderConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ModelRouterService {

    private final ModelProviderConfigMapper modelConfigMapper;

    public ModelProviderConfig resolveConfig(Long modelConfigId) {
        ModelProviderConfig config = null;
        if (modelConfigId != null) {
            config = modelConfigMapper.findById(modelConfigId);
        }
        if (config == null) {
            config = modelConfigMapper.findDefault();
        }
        if (config == null) {
            return ModelProviderConfig.builder()
                    .name("NexusFlow Demo Engine")
                    .provider("DEMO")
                    .baseUrl("local://demo")
                    .apiKey("")
                    .chatModel("nexusflow-demo-v1")
                    .embeddingModel("local-semantic-1536")
                    .temperature(0.3)
                    .maxTokens(2048)
                    .demoMode(true)
                    .isDefault(true)
                    .enabled(true)
                    .build();
        }
        return config;
    }

    public boolean isLiveLlmAvailable(ModelProviderConfig config) {
        if (config == null || Boolean.TRUE.equals(config.getDemoMode())) {
            return false;
        }
        String key = config.getApiKey();
        return StringUtils.hasText(key)
                && !key.equalsIgnoreCase("demo-key")
                && !key.startsWith("sk-your-")
                && StringUtils.hasText(config.getBaseUrl())
                && StringUtils.hasText(config.getChatModel());
    }

    public boolean isLiveEmbeddingAvailable(ModelProviderConfig config) {
        return isLiveLlmAvailable(config)
                && StringUtils.hasText(config.getEmbeddingModel())
                && !config.getEmbeddingModel().startsWith("local-");
    }

    /**
     * 基于 Spring AI 动态构建兼容 OpenAI 协议的 ChatClient（支持 OpenAI / DeepSeek / 通义千问 / 硅基流动 / 中转站）
     */
    public ChatClient createChatClient(ModelProviderConfig config) {
        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(normalizeBaseUrl(config.getBaseUrl()))
                .apiKey(config.getApiKey())
                .build();

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.getChatModel())
                .temperature(config.getTemperature() != null ? config.getTemperature() : 0.3)
                .maxTokens(config.getMaxTokens() != null ? config.getMaxTokens() : 2048)
                .build();

        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(options)
                .build();

        return ChatClient.builder(chatModel).build();
    }

    public OpenAiEmbeddingModel createEmbeddingModel(ModelProviderConfig config) {
        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(normalizeBaseUrl(config.getBaseUrl()))
                .apiKey(config.getApiKey())
                .build();

        OpenAiEmbeddingOptions options = OpenAiEmbeddingOptions.builder()
                .model(config.getEmbeddingModel())
                .build();

        return new OpenAiEmbeddingModel(openAiApi, MetadataMode.EMBED, options);
    }

    private String normalizeBaseUrl(String baseUrl) {
        String url = baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        // Spring AI OpenAiApi automatically appends /v1/chat/completions
        if (url.endsWith("/v1")) {
            url = url.substring(0, url.length() - 3);
        }
        return url;
    }
}
