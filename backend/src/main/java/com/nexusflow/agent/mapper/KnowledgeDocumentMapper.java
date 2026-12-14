package com.nexusflow.agent.mapper;

import com.nexusflow.agent.domain.entity.KnowledgeDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface KnowledgeDocumentMapper {
    int insert(KnowledgeDocument document);
    int updateStatusAndChunks(@Param("id") Long id, @Param("status") String status, @Param("chunkCount") int chunkCount, @Param("summary") String summary);
    int deleteById(@Param("id") Long id);
    KnowledgeDocument findById(@Param("id") Long id);
    KnowledgeDocument findByFilename(@Param("filename") String filename);
    List<KnowledgeDocument> findAllOrderByCreatedDesc();
    long countAll();
}
