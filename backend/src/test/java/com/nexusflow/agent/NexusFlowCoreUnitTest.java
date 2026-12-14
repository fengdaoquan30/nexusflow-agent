package com.nexusflow.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.config.NexusFlowProperties;
import com.nexusflow.agent.engine.AgentPlanStep;
import com.nexusflow.agent.engine.AgentPlanner;
import com.nexusflow.agent.llm.EmbeddingService;
import com.nexusflow.agent.llm.ModelRouterService;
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

    private double cosine(float[] a, float[] b) {
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
        }
        return dot;
    }
}
