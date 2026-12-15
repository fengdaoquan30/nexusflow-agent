package com.nexusflow.agent.rag;

import com.nexusflow.agent.domain.dto.RagHit;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RRF（Reciprocal Rank Fusion，倒数排名融合）重排序器。
 *
 * 公式：RRF(d) = w_vec / (k + rank_vec(d)) + w_kw / (k + rank_kw(d))
 *
 * 工程意义：
 * 1) 向量余弦相似度与关键词词频打分处于不同量纲，直接加权求和容易失真；
 * 2) RRF 仅依赖各路候选集的排名位置（1-based rank），天然消除量纲差异；
 * 3) 同时被「语义路」和「关键词路」召回的文档会获得双路叠加得分（BOTH），显著提升 Top-K 精准度。
 */
@Component
public class RrfRanker {

    public static final int DEFAULT_K = 60;
    public static final double DEFAULT_VECTOR_WEIGHT = 0.6;
    public static final double DEFAULT_KEYWORD_WEIGHT = 0.4;

    public List<RagHit> fuse(List<RagHit> vectorHits, List<RagHit> keywordHits, int topK) {
        return fuse(vectorHits, keywordHits, topK, DEFAULT_K, DEFAULT_VECTOR_WEIGHT, DEFAULT_KEYWORD_WEIGHT);
    }

    public List<RagHit> fuse(List<RagHit> vectorHits,
                             List<RagHit> keywordHits,
                             int topK,
                             int k,
                             double vectorWeight,
                             double keywordWeight) {
        Map<Long, RagHit> merged = new LinkedHashMap<>();

        // 1. 累加语义向量路排名得分
        if (vectorHits != null) {
            for (int i = 0; i < vectorHits.size(); i++) {
                RagHit hit = vectorHits.get(i);
                int rank = i + 1;
                double contribution = vectorWeight / (k + rank);
                RagHit entry = merged.computeIfAbsent(hit.getChunkId(), id -> RagHit.builder()
                        .chunkId(hit.getChunkId())
                        .documentId(hit.getDocumentId())
                        .filename(hit.getFilename())
                        .chunkIndex(hit.getChunkIndex())
                        .content(hit.getContent())
                        .rrfScore(0.0)
                        .matchSource("VECTOR")
                        .build());
                entry.setVectorScore(round4(hit.getSimilarity()));
                entry.setRrfScore(entry.getRrfScore() + contribution);
            }
        }

        // 2. 累加关键词路排名得分，若双路同时命中则标记为 BOTH
        if (keywordHits != null) {
            for (int i = 0; i < keywordHits.size(); i++) {
                RagHit hit = keywordHits.get(i);
                int rank = i + 1;
                double contribution = keywordWeight / (k + rank);
                RagHit existing = merged.get(hit.getChunkId());
                if (existing == null) {
                    merged.put(hit.getChunkId(), RagHit.builder()
                            .chunkId(hit.getChunkId())
                            .documentId(hit.getDocumentId())
                            .filename(hit.getFilename())
                            .chunkIndex(hit.getChunkIndex())
                            .content(hit.getContent())
                            .keywordScore(round4(hit.getSimilarity()))
                            .rrfScore(contribution)
                            .matchSource("KEYWORD")
                            .build());
                } else {
                    existing.setKeywordScore(round4(hit.getSimilarity()));
                    existing.setRrfScore(existing.getRrfScore() + contribution);
                    existing.setMatchSource("BOTH");
                }
            }
        }

        // 理论上最高 RRF 得分（双路均为第 1 名时）用于将展示分归一化到 0~1 直观区间
        double theoreticalMaxRrf = (vectorWeight + keywordWeight) / (k + 1.0);

        return merged.values().stream()
                .sorted(Comparator.comparingDouble((RagHit h) -> h.getRrfScore() != null ? h.getRrfScore() : 0.0).reversed())
                .limit(Math.max(1, topK))
                .peek(h -> {
                    double rawRrf = h.getRrfScore() != null ? h.getRrfScore() : 0.0;
                    h.setRrfScore(round6(rawRrf));
                    double normalized = theoreticalMaxRrf > 0 ? Math.min(1.0, rawRrf / theoreticalMaxRrf) : 0.0;
                    h.setSimilarity(round4(normalized));
                })
                .toList();
    }

    private double round4(Double val) {
        if (val == null) {
            return 0.0;
        }
        return BigDecimal.valueOf(val).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private double round6(double val) {
        return BigDecimal.valueOf(val).setScale(6, RoundingMode.HALF_UP).doubleValue();
    }
}
