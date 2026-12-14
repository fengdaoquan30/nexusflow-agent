package com.nexusflow.agent.llm;

import com.nexusflow.agent.config.NexusFlowProperties;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 向量化服务：
 * 1) 优先调用配置的 Spring AI OpenAiEmbeddingModel（支持 OpenAI / 硅基流动 / 通义千问等）；
 * 2) 若处于演示模式或当前模型未配置 Embedding 服务，则自动回退至 1536 维中英文 N-gram 语义哈希向量，
 *    确保 pgvector 写入与余弦相似度 (<=>) 检索始终端到端真实可用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingService {

    private static final Pattern EN_WORD = Pattern.compile("[a-z0-9_\\-]{2,}");

    private final ModelRouterService modelRouterService;
    private final NexusFlowProperties properties;

    public float[] embed(String text) {
        return embed(text, null);
    }

    public float[] embed(String text, Long modelConfigId) {
        int dim = properties.getRag().getVectorDimension();
        ModelProviderConfig config = modelRouterService.resolveConfig(modelConfigId);

        if (modelRouterService.isLiveEmbeddingAvailable(config)) {
            try {
                OpenAiEmbeddingModel embeddingModel = modelRouterService.createEmbeddingModel(config);
                float[] raw = embeddingModel.embed(text);
                if (raw != null && raw.length > 0) {
                    return alignDimension(raw, dim);
                }
            } catch (Exception ex) {
                log.warn("Remote embedding failed ({}), falling back to local semantic hash embedding: {}",
                        config.getEmbeddingModel(), ex.getMessage());
            }
        }
        return localSemanticEmbed(text, dim);
    }

    public String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 9 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(String.format(Locale.ROOT, "%.6f", vector[i]));
        }
        sb.append(']');
        return sb.toString();
    }

    private float[] alignDimension(float[] raw, int targetDim) {
        float[] aligned = new float[targetDim];
        if (raw.length == targetDim) {
            System.arraycopy(raw, 0, aligned, 0, targetDim);
        } else if (raw.length > targetDim) {
            for (int i = 0; i < raw.length; i++) {
                aligned[i % targetDim] += raw[i];
            }
        } else {
            System.arraycopy(raw, 0, aligned, 0, raw.length);
        }
        return l2Normalize(aligned);
    }

    /**
     * 确定性中英文多粒度 N-gram 特征哈希向量（1536维 L2 归一化），使 pgvector 余弦检索对中文和英文关键词均有高区分度。
     */
    private float[] localSemanticEmbed(String text, int dim) {
        float[] vec = new float[dim];
        if (text == null || text.isBlank()) {
            vec[0] = 1.0f;
            return vec;
        }

        String normalized = text.toLowerCase(Locale.ROOT).trim();

        // 1. 英文词及词干子串
        Matcher matcher = EN_WORD.matcher(normalized);
        while (matcher.find()) {
            String token = matcher.group();
            addFeature(vec, "w:" + token, 2.5f);
            if (token.length() >= 4) {
                for (int i = 0; i <= token.length() - 3; i++) {
                    addFeature(vec, "g:" + token.substring(i, i + 3), 0.7f);
                }
            }
        }

        // 2. 中文字符 unigram + bigram + trigram
        List<Character> cjk = new ArrayList<>();
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (isCjk(ch)) {
                cjk.add(ch);
                addFeature(vec, "c1:" + ch, 1.4f);
            }
        }
        for (int i = 0; i < cjk.size() - 1; i++) {
            addFeature(vec, "c2:" + cjk.get(i) + cjk.get(i + 1), 2.8f);
        }
        for (int i = 0; i < cjk.size() - 2; i++) {
            addFeature(vec, "c3:" + cjk.get(i) + cjk.get(i + 1) + cjk.get(i + 2), 2.2f);
        }

        return l2Normalize(vec);
    }

    private void addFeature(float[] vec, String feature, float weight) {
        int h1 = murmurMix(feature.hashCode());
        int h2 = murmurMix(h1 ^ 0x9e3779b9);
        int idx1 = Math.floorMod(h1, vec.length);
        int idx2 = Math.floorMod(h2, vec.length);
        float sign1 = (h1 & 1) == 0 ? 1.0f : -1.0f;
        float sign2 = (h2 & 1) == 0 ? 1.0f : -1.0f;
        vec[idx1] += sign1 * weight;
        vec[idx2] += sign2 * (weight * 0.5f);
    }

    private int murmurMix(int h) {
        h ^= (h >>> 16);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        h *= 0xc2b2ae35;
        h ^= (h >>> 16);
        return h;
    }

    private boolean isCjk(char ch) {
        return ch >= 0x4E00 && ch <= 0x9FFF;
    }

    private float[] l2Normalize(float[] vec) {
        double sumSq = 0.0;
        for (float v : vec) {
            sumSq += (double) v * v;
        }
        if (sumSq <= 1e-12) {
            vec[0] = 1.0f;
            return vec;
        }
        float norm = (float) Math.sqrt(sumSq);
        for (int i = 0; i < vec.length; i++) {
            vec[i] /= norm;
        }
        return vec;
    }
}
