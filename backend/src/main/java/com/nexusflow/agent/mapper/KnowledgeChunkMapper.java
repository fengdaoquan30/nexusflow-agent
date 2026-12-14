package com.nexusflow.agent.mapper;

import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.entity.KnowledgeChunk;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface KnowledgeChunkMapper {
    int insert(KnowledgeChunk chunk);
    List<KnowledgeChunk> findByDocumentId(@Param("documentId") Long documentId);
    int deleteByDocumentId(@Param("documentId") Long documentId);

    /**
     * 基于 pgvector 余弦距离 (<=>) 与 HNSW 索引执行 Top-K 相似度检索
     */
    List<RagHit> searchSimilar(@Param("queryVector") String queryVector,
                               @Param("topK") int topK,
                               @Param("minSimilarity") double minSimilarity);
}
