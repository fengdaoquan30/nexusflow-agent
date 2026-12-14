package com.nexusflow.agent.mapper;

import com.nexusflow.agent.domain.entity.AgentExecution;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AgentExecutionMapper {
    int insert(AgentExecution execution);
    int updateStateAndPlan(@Param("id") Long id, @Param("state") String state, @Param("planJson") String planJson);
    int completeExecution(@Param("id") Long id,
                          @Param("state") String state,
                          @Param("iterationCount") int iterationCount,
                          @Param("totalDurationMs") long totalDurationMs,
                          @Param("errorMessage") String errorMessage);
    AgentExecution findById(@Param("id") Long id);
    List<AgentExecution> findBySessionId(@Param("sessionId") Long sessionId);
}
