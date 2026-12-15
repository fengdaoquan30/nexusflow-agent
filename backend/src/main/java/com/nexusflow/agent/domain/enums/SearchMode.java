package com.nexusflow.agent.domain.enums;

/**
 * RAG 知识库检索模式：
 * - HYBRID:  双路混合检索（pgvector 语义向量 + PostgreSQL 关键词打分）+ RRF 倒数排名融合
 * - VECTOR:  纯向量余弦相似度检索（pgvector <=> HNSW）
 * - KEYWORD: 纯关键词精确命中检索（MyBatis 动态 SQL 词项覆盖率打分）
 */
public enum SearchMode {
    HYBRID,
    VECTOR,
    KEYWORD;

    public static SearchMode fromString(String value) {
        if (value == null || value.isBlank()) {
            return HYBRID;
        }
        try {
            return SearchMode.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return HYBRID;
        }
    }
}
