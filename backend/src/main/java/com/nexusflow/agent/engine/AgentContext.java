package com.nexusflow.agent.engine;

import com.nexusflow.agent.domain.dto.RagHit;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.domain.enums.AgentState;
import com.nexusflow.agent.domain.enums.SearchMode;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Data
public class AgentContext {
    private final Long sessionId;
    private final Long executionId;
    private final String userQuery;
    private final ModelProviderConfig modelConfig;
    private final boolean enableRag;
    private final boolean enableTools;
    private final int topK;
    private final SearchMode searchMode;
    private final int maxIterations;
    private final long startTimeMs;

    private AgentState state = AgentState.IDLE;
    private List<AgentPlanStep> plan = new ArrayList<>();
    private List<RagHit> ragHits = new ArrayList<>();
    private List<String> observations = new ArrayList<>();
    private int iterationCount = 0;
    private final AtomicInteger stepSequence = new AtomicInteger(0);

    public AgentContext(Long sessionId,
                        Long executionId,
                        String userQuery,
                        ModelProviderConfig modelConfig,
                        boolean enableRag,
                        boolean enableTools,
                        int topK,
                        SearchMode searchMode,
                        int maxIterations) {
        this.sessionId = sessionId;
        this.executionId = executionId;
        this.userQuery = userQuery;
        this.modelConfig = modelConfig;
        this.enableRag = enableRag;
        this.enableTools = enableTools;
        this.topK = topK;
        this.searchMode = searchMode != null ? searchMode : SearchMode.HYBRID;
        this.maxIterations = maxIterations;
        this.startTimeMs = System.currentTimeMillis();
    }

    public int nextStepIndex() {
        return stepSequence.incrementAndGet();
    }

    public long elapsedMs() {
        return System.currentTimeMillis() - startTimeMs;
    }
}
