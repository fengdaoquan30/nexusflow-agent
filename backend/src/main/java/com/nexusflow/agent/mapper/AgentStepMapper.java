package com.nexusflow.agent.mapper;

import com.nexusflow.agent.domain.entity.AgentStep;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AgentStepMapper {
    int insert(AgentStep step);
    List<AgentStep> findByExecutionId(@Param("executionId") Long executionId);
}
