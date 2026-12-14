package com.reasonix.agent.controller;

import com.reasonix.agent.domain.dto.ApiResponse;
import com.reasonix.agent.domain.dto.RagHit;
import com.reasonix.agent.domain.dto.RagSearchRequest;
import com.reasonix.agent.domain.entity.KnowledgeChunk;
import com.reasonix.agent.domain.entity.KnowledgeDocument;
import com.reasonix.agent.rag.KnowledgeBaseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeBaseService knowledgeBaseService;

    @GetMapping("/documents")
    public ApiResponse<List<KnowledgeDocument>> listDocuments() {
        return ApiResponse.ok(knowledgeBaseService.listDocuments());
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<KnowledgeDocument> upload(@RequestParam("file") MultipartFile file) throws IOException {
        return ApiResponse.ok("文档向量化入库成功", knowledgeBaseService.ingestMultipartFile(file));
    }

    @PostMapping("/documents/text")
    public ApiResponse<KnowledgeDocument> ingestText(@RequestBody Map<String, String> payload) {
        String filename = payload.getOrDefault("filename", "note.md");
        String content = payload.getOrDefault("content", "");
        if (content.isBlank()) {
            throw new IllegalArgumentException("文本内容不能为空");
        }
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf('.') + 1) : "md";
        return ApiResponse.ok("文本知识入库成功", knowledgeBaseService.ingestText(filename, ext, 0, content));
    }

    @GetMapping("/documents/{id}/chunks")
    public ApiResponse<List<KnowledgeChunk>> listChunks(@PathVariable Long id) {
        return ApiResponse.ok(knowledgeBaseService.listChunks(id));
    }

    @DeleteMapping("/documents/{id}")
    public ApiResponse<Void> deleteDocument(@PathVariable Long id) {
        knowledgeBaseService.deleteDocument(id);
        return ApiResponse.ok("文档已删除", null);
    }

    @PostMapping("/search")
    public ApiResponse<List<RagHit>> search(@Valid @RequestBody RagSearchRequest request) {
        return ApiResponse.ok(knowledgeBaseService.search(
                request.getQuery(), request.getTopK(), request.getMinSimilarity()));
    }
}
