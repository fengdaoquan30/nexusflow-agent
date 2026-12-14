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
public class KnowledgeDocument {
    private Long id;
    private String filename;
    private String fileType;
    private Long fileSize;
    private Integer chunkCount;
    private String status;
    private String summary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
