package com.nexusflow.agent.controller;

import com.nexusflow.agent.domain.dto.ApiResponse;
import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.dto.RagSearchRequest;
import com.nexusflow.agent.domain.entity.KnowledgeChunk;
import com.nexusflow.agent.domain.entity.KnowledgeDocument;
import com.nexusflow.agent.domain.enums.SearchMode;
import com.nexusflow.agent.rag.KnowledgeBaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "3. RAG 向量知识库 (pgvector)", description = "文档解析切片、1536 维向量化写入与 HNSW 余弦相似度 Top-K 检索")
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeBaseService knowledgeBaseService;

    @Operation(summary = "列出已索引知识库文档")
    @GetMapping("/documents")
    public ApiResponse<List<KnowledgeDocument>> listDocuments() {
        return ApiResponse.ok(knowledgeBaseService.listDocuments());
    }

    @Operation(summary = "上传文档并向量化入库", description = "支持 TXT / Markdown / PDF 文件解析、滑动窗口切分与 pgvector 存储")
    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<KnowledgeDocument> upload(@RequestParam("file") MultipartFile file) throws IOException {
        return ApiResponse.ok("文档向量化入库成功", knowledgeBaseService.ingestMultipartFile(file));
    }

    @Operation(summary = "直接录入纯文本知识并向量化入库")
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

    @Operation(summary = "查看指定文档的全部向量切片")
    @GetMapping("/documents/{id}/chunks")
    public ApiResponse<List<KnowledgeChunk>> listChunks(@PathVariable Long id) {
        return ApiResponse.ok(knowledgeBaseService.listChunks(id));
    }

    @Operation(summary = "删除文档及关联向量切片")
    @DeleteMapping("/documents/{id}")
    public ApiResponse<Void> deleteDocument(@PathVariable Long id) {
        knowledgeBaseService.deleteDocument(id);
        return ApiResponse.ok("文档已删除", null);
    }

    @Operation(summary = "执行知识库检索（支持 HYBRID 混合 RRF / VECTOR 纯向量 / KEYWORD 纯关键词）")
    @PostMapping("/search")
    public ApiResponse<List<RagHit>> search(@Valid @RequestBody RagSearchRequest request) {
        return ApiResponse.ok(knowledgeBaseService.search(
                request.getQuery(),
                request.getTopK(),
                request.getMinSimilarity(),
                SearchMode.fromString(request.getSearchMode())));
    }
}
