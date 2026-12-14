package com.nexusflow.agent.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.config.NexusFlowProperties;
import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.entity.KnowledgeChunk;
import com.nexusflow.agent.domain.entity.KnowledgeDocument;
import com.nexusflow.agent.llm.EmbeddingService;
import com.nexusflow.agent.mapper.KnowledgeChunkMapper;
import com.nexusflow.agent.mapper.KnowledgeDocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeBaseService {

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final DocumentParser documentParser;
    private final TextChunker textChunker;
    private final EmbeddingService embeddingService;
    private final NexusFlowProperties properties;
    private final ObjectMapper objectMapper;

    @Transactional
    public KnowledgeDocument ingestMultipartFile(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "untitled.txt";
        String fileType = documentParser.extractExtension(filename);
        String text = documentParser.parse(file);
        if (text.isBlank()) {
            throw new IllegalArgumentException("文档解析内容为空，请上传包含有效文本的 TXT / MD / PDF 文件");
        }
        return ingestText(filename, fileType, file.getSize(), text);
    }

    @Transactional
    public KnowledgeDocument ingestText(String filename, String fileType, long fileSize, String content) {
        String cleaned = documentParser.cleanText(content);
        List<String> chunks = textChunker.chunk(cleaned);
        String summary = cleaned.length() > 160 ? cleaned.substring(0, 160) + "..." : cleaned;

        KnowledgeDocument doc = KnowledgeDocument.builder()
                .filename(filename)
                .fileType(fileType)
                .fileSize(fileSize > 0 ? fileSize : cleaned.getBytes(StandardCharsets.UTF_8).length)
                .chunkCount(chunks.size())
                .status("INDEXING")
                .summary(summary)
                .build();
        documentMapper.insert(doc);

        for (int i = 0; i < chunks.size(); i++) {
            String chunkText = chunks.get(i);
            float[] vector = embeddingService.embed(chunkText);
            String literal = embeddingService.toVectorLiteral(vector);
            String metaJson;
            try {
                metaJson = objectMapper.writeValueAsString(Map.of(
                        "filename", filename,
                        "chunkIndex", i,
                        "totalChunks", chunks.size()
                ));
            } catch (Exception e) {
                metaJson = "{}";
            }

            KnowledgeChunk chunk = KnowledgeChunk.builder()
                    .documentId(doc.getId())
                    .chunkIndex(i)
                    .content(chunkText)
                    .tokenCount(textChunker.estimateTokens(chunkText))
                    .metadataJson(metaJson)
                    .embeddingLiteral(literal)
                    .build();
            chunkMapper.insert(chunk);
        }

        documentMapper.updateStatusAndChunks(doc.getId(), "INDEXED", chunks.size(), summary);
        doc.setStatus("INDEXED");
        log.info("Indexed document [{}] (id={}) into {} pgvector chunks", filename, doc.getId(), chunks.size());
        return documentMapper.findById(doc.getId());
    }

    public List<RagHit> search(String query, Integer topK, Double minSimilarity) {
        int k = (topK != null && topK > 0) ? Math.min(topK, 20) : properties.getAgent().getDefaultTopK();
        double threshold = (minSimilarity != null) ? minSimilarity : properties.getAgent().getMinSimilarity();

        float[] queryVec = embeddingService.embed(query);
        String literal = embeddingService.toVectorLiteral(queryVec);
        return chunkMapper.searchSimilar(literal, k, threshold);
    }

    public List<KnowledgeDocument> listDocuments() {
        return documentMapper.findAllOrderByCreatedDesc();
    }

    public List<KnowledgeChunk> listChunks(Long documentId) {
        return chunkMapper.findByDocumentId(documentId);
    }

    @Transactional
    public void deleteDocument(Long documentId) {
        chunkMapper.deleteByDocumentId(documentId);
        documentMapper.deleteById(documentId);
    }
}
