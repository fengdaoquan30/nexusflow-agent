package com.nexusflow.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagHit {
    private Long chunkId;
    private Long documentId;
    private String filename;
    private Integer chunkIndex;
    private String content;
    /**
     * 主展示相关度（0~1）：VECTOR 模式为余弦相似度，KEYWORD 模式为关键词命中率，HYBRID 模式为归一化融合得分
     */
    private Double similarity;
    /**
     * 语义向量路余弦相似度（未命中时为 null）
     */
    private Double vectorScore;
    /**
     * 关键词路匹配得分（未命中时为 null）
     */
    private Double keywordScore;
    /**
     * 原始 RRF 倒数排名融合得分：w_vec/(k+rank_vec) + w_kw/(k+rank_kw)
     */
    private Double rrfScore;
    /**
     * 命中来源标记：BOTH（双路共振）| VECTOR（仅语义）| KEYWORD（仅关键词）
     */
    private String matchSource;
}
