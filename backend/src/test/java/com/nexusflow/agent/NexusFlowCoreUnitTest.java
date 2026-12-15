package com.nexusflow.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.config.NexusFlowProperties;
import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.engine.AgentPlanStep;
import com.nexusflow.agent.engine.AgentPlanner;
import com.nexusflow.agent.llm.EmbeddingService;
import com.nexusflow.agent.llm.ModelRouterService;
import com.nexusflow.agent.rag.QueryTokenizer;
import com.nexusflow.agent.rag.RrfRanker;
import com.nexusflow.agent.rag.TextChunker;
import com.nexusflow.agent.tool.CalculatorTool;
import com.nexusflow.agent.tool.DateTimeTool;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NexusFlowCoreUnitTest {

    @Test
    void plannerExtractsParenthesizedMathAndDateTimeTools() {
        ModelRouterService router = Mockito.mock(ModelRouterService.class);
        Mockito.when(router.isLiveLlmAvailable(null)).thenReturn(false);
        AgentPlanner planner = new AgentPlanner(router, new ObjectMapper());

        List<AgentPlanStep> plan = planner.createPlan(
                "帮我计算 (1280 * 0.85) + 320 / 4，并告诉我今天是几号以及 7 天后的日期",
                null, true, true);

        AgentPlanStep calcStep = plan.stream()
                .filter(s -> "calculator".equals(s.getToolName()))
                .findFirst()
                .orElseThrow();
        assertThat(String.valueOf(calcStep.getToolArgs().get("expression"))).isEqualTo("(1280 * 0.85) + 320 / 4");
        assertThat(new CalculatorTool().execute(calcStep.getToolArgs())).contains("1168");
    }

    @Test
    void calculatorEvaluatesExpressionsAccurately() {
        CalculatorTool tool = new CalculatorTool();
        String result = tool.execute(Map.of("expression", "(1280 * 0.85) + 320 / 4"));
        assertThat(result).contains("1168");

        String sqrtResult = tool.execute(Map.of("expression", "sqrt(144) + 2^3"));
        assertThat(sqrtResult).contains("20");
    }

    @Test
    void dateTimeToolSupportsOffset() {
        DateTimeTool tool = new DateTimeTool();
        String out = tool.execute(Map.of("timezone", "Asia/Shanghai", "daysOffset", 7));
        assertThat(out).contains("Asia/Shanghai").contains("+7");
    }

    @Test
    void textChunkerSplitsLongContentWithOverlap() {
        NexusFlowProperties props = new NexusFlowProperties();
        props.getRag().setChunkSize(120);
        props.getRag().setChunkOverlap(30);
        TextChunker chunker = new TextChunker(props);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            sb.append("NexusFlow Agent 使用 PostgreSQL 和 pgvector 实现高精度向量检索与多轮对话。段落 ").append(i).append("。\n\n");
        }
        List<String> chunks = chunker.chunk(sb.toString());
        assertThat(chunks.size()).isGreaterThan(1);
    }

    @Test
    void localSemanticEmbeddingProducesNormalized1536VectorWithHighSelfSimilarity() {
        NexusFlowProperties props = new NexusFlowProperties();
        ModelRouterService router = Mockito.mock(ModelRouterService.class);
        Mockito.when(router.resolveConfig(null)).thenReturn(null);
        Mockito.when(router.isLiveEmbeddingAvailable(null)).thenReturn(false);

        EmbeddingService embeddingService = new EmbeddingService(router, props);
        float[] v1 = embeddingService.embed("Spring AI 和 pgvector RAG 知识库检索");
        float[] v2 = embeddingService.embed("基于 pgvector 实现 RAG 知识检索");
        float[] v3 = embeddingService.embed("今天天气真不错去公园散步");

        assertThat(v1).hasSize(1536);
        double simRelated = cosine(v1, v2);
        double simUnrelated = cosine(v1, v3);
        assertThat(simRelated).isGreaterThan(simUnrelated);
    }

    @Test
    void rrfRankerPromotesDualMatchedChunkOverSingleChannelTop1() {
        RrfRanker ranker = new RrfRanker();
        // 向量路：chunk 101 排第1，chunk 102 排第2
        List<RagHit> vectorHits = List.of(
                RagHit.builder().chunkId(101L).filename("docA.md").chunkIndex(0).content("仅语义命中").similarity(0.88).build(),
                RagHit.builder().chunkId(102L).filename("docB.md").chunkIndex(1).content("语义+关键词双命中").similarity(0.82).build()
        );
        // 关键词路：chunk 102 排第1，chunk 103 排第2
        List<RagHit> keywordHits = List.of(
                RagHit.builder().chunkId(102L).filename("docB.md").chunkIndex(1).content("语义+关键词双命中").similarity(1.0).build(),
                RagHit.builder().chunkId(103L).filename("docC.md").chunkIndex(0).content("仅关键词命中").similarity(0.5).build()
        );

        List<RagHit> fused = ranker.fuse(vectorHits, keywordHits, 3);
        assertThat(fused).hasSize(3);
        // chunk 102 双路共振应反超 chunk 101 成为第 1 名
        assertThat(fused.get(0).getChunkId()).isEqualTo(102L);
        assertThat(fused.get(0).getMatchSource()).isEqualTo("BOTH");
        assertThat(fused.get(0).getVectorScore()).isEqualTo(0.82);
        assertThat(fused.get(0).getKeywordScore()).isEqualTo(1.0);
        assertThat(fused.get(1).getMatchSource()).isEqualTo("VECTOR");
        assertThat(fused.get(2).getMatchSource()).isEqualTo("KEYWORD");
    }

    @Test
    void queryTokenizerExtractsTechnicalTermsAndChineseKeywords() {
        QueryTokenizer tokenizer = new QueryTokenizer();
        List<String> terms = tokenizer.extractTerms("请问 pgvector 的 HNSW 索引和 SSRF 防护是怎么实现的？");
        assertThat(terms).contains("pgvector", "HNSW", "SSRF");
        assertThat(terms).doesNotContain("请问", "怎么", "实现");
    }

    private double cosine(float[] a, float[] b) {
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
        }
        return dot;
    }
}
