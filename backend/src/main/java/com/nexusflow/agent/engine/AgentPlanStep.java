package com.nexusflow.agent.engine;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentPlanStep {
    private int stepNo;
    private String goal;
    /**
     * RAG_SEARCH | TOOL_CALL | SYNTHESIZE
     */
    private String actionType;
    private String toolName;
    private Map<String, Object> toolArgs;
}
