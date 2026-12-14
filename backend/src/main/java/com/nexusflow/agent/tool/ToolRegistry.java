package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.ToolDescriptor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Tool Calling 工具注册中心：集中管理外部工具元数据与执行分发
 */
@Component
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public ToolRegistry(List<AgentTool> toolBeans) {
        for (AgentTool tool : toolBeans) {
            tools.put(tool.getName(), tool);
        }
    }

    public List<ToolDescriptor> listDescriptors() {
        return tools.values().stream()
                .map(AgentTool::getDescriptor)
                .toList();
    }

    public Collection<AgentTool> getAllTools() {
        return tools.values();
    }

    public Optional<AgentTool> findTool(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public String invoke(String toolName, Map<String, Object> arguments) {
        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            return "错误: 未找到名为 `" + toolName + "` 的注册工具";
        }
        return tool.execute(arguments);
    }
}
