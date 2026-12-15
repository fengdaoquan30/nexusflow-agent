package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.dto.ToolDescriptor;
import com.nexusflow.agent.domain.enums.SearchMode;
import com.nexusflow.agent.rag.KnowledgeBaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 基于 pgvector 向量数据库的 RAG 知识检索工具
 */
@Component
@RequiredArgsConstructor
public class KnowledgeSearchTool implements AgentTool {

    private final KnowledgeBaseService knowledgeBaseService;

    @Override
    public String getName() {
        return "knowledge_search";
    }

    @Override
    public ToolDescriptor getDescriptor() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of(
                "query", Map.of("type", "string", "description", "需要在向量知识库中检索的问题或关键词"),
                "topK", Map.of("type", "integer", "description", "返回最相关的切片数量，默认 4"),
                "searchMode", Map.of("type", "string", "description", "检索模式：HYBRID（默认混合+RRF）/ VECTOR / KEYWORD")
        ));
        schema.put("required", new String[]{"query"});

        return ToolDescriptor.builder()
                .name(getName())
                .displayName("Hybrid RAG 知识库检索")
                .description("支持 pgvector 语义向量 + 关键词双路混合检索（RRF 重排），为 Agent 提供高召回率上下文依据")
                .category("RAG")
                .parametersSchema(schema)
                .exampleInput("{\"query\": \"NexusFlow Agent 状态机和 HNSW 索引是如何设计的\", \"topK\": 3, \"searchMode\": \"HYBRID\"}")
                .build();
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String query = arguments != null && arguments.get("query") != null
                ? String.valueOf(arguments.get("query")).trim()
                : "";
        if (query.isEmpty()) {
            return "错误: 缺少检索 query 参数";
        }
        int topK = 4;
        if (arguments.get("topK") != null) {
            try {
                topK = Integer.parseInt(String.valueOf(arguments.get("topK")));
            } catch (NumberFormatException ignored) {
            }
        }

        SearchMode mode = arguments.get("searchMode") != null
                ? SearchMode.fromString(String.valueOf(arguments.get("searchMode")))
                : SearchMode.HYBRID;

        List<RagHit> hits = knowledgeBaseService.search(query, topK, 0.08, mode);
        if (hits.isEmpty()) {
            return "未在知识库中检索到与「" + query + "」高度相关的片段（模式: " + mode + "）。";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("共命中 ").append(hits.size()).append(" 条知识片段（检索模式: ").append(mode).append("）：\n");
        for (int i = 0; i < hits.size(); i++) {
            RagHit h = hits.get(i);
            sb.append(String.format("[%d] 来源: %s (片段#%d, 命中方式: %s, 综合分 %.2f%%)\n%s\n\n",
                    i + 1, h.getFilename(), h.getChunkIndex() + 1, h.getMatchSource(), h.getSimilarity() * 100, h.getContent()));
        }
        return sb.toString().trim();
    }
}
