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
     * 语义路：基于 pgvector 余弦距离 (<=>) 与 HNSW 索引执行 Top-K 相似度检索
     */
    List<RagHit> searchSimilar(@Param("queryVector") String queryVector,
                               @Param("topK") int topK,
                               @Param("minSimilarity") double minSimilarity);

    /**
     * 关键词路：基于 MyBatis 动态 SQL 计算多词项精确覆盖率得分（防 SQL 注入参数化绑定）
     */
    List<RagHit> searchByKeywords(@Param("terms") List<String> terms,
                                  @Param("termCount") double termCount,
                                  @Param("topK") int topK);
}
