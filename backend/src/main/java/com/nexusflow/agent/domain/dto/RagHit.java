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
    private Double similarity;
}
