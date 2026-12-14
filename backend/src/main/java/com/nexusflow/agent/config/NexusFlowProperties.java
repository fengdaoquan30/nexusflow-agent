package com.nexusflow.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "nexusflow")
public class NexusFlowProperties {

    private AgentProps agent = new AgentProps();
    private RagProps rag = new RagProps();

    @Data
    public static class AgentProps {
        private int maxIterations = 5;
        private int historyWindowSize = 10;
        private int defaultTopK = 4;
        private double minSimilarity = 0.12;
    }

    @Data
    public static class RagProps {
        private int chunkSize = 420;
        private int chunkOverlap = 80;
        private int vectorDimension = 1536;
    }
}
