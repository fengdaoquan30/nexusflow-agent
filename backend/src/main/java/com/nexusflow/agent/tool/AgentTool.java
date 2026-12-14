package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.ToolDescriptor;

import java.util.Map;

/**
 * 可扩展 Agent 外部工具统一接口
 */
public interface AgentTool {

    String getName();

    ToolDescriptor getDescriptor();

    String execute(Map<String, Object> arguments);
}
