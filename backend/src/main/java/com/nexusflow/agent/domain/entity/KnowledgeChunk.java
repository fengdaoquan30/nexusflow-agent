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
public class KnowledgeChunk {
    private Long id;
    private Long documentId;
    private Integer chunkIndex;
    private String content;
    private Integer tokenCount;
    private String metadataJson;
    /**
     * pgvector 字符串字面量表示，例如 "[0.012,-0.034,...]"
     */
    private String embeddingLiteral;
    private LocalDateTime createdAt;
}
