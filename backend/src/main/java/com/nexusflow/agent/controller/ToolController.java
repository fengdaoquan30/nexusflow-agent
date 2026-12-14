package com.nexusflow.agent.controller;

import com.nexusflow.agent.domain.dto.ApiResponse;
import com.nexusflow.agent.domain.dto.ToolDescriptor;
import com.nexusflow.agent.tool.ToolRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "4. Tool Calling 工具注册中心", description = "查询已注册外部工具元数据与 JSON Schema，并支持在线单步调用测试")
@RestController
@RequestMapping("/api/tools")
@RequiredArgsConstructor
public class ToolController {

    private final ToolRegistry toolRegistry;

    @Operation(summary = "获取全部已注册工具清单")
    @GetMapping
    public ApiResponse<List<ToolDescriptor>> listTools() {
        return ApiResponse.ok(toolRegistry.listDescriptors());
    }

    @Operation(summary = "在线单步调试指定工具")
    @PostMapping("/{toolName}/invoke")
    public ApiResponse<Map<String, Object>> invokeTool(
            @PathVariable String toolName,
            @RequestBody(required = false) Map<String, Object> arguments) {
        long start = System.currentTimeMillis();
        String output = toolRegistry.invoke(toolName, arguments != null ? arguments : Map.of());
        long durationMs = System.currentTimeMillis() - start;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("toolName", toolName);
        data.put("output", output);
        data.put("durationMs", durationMs);
        return ApiResponse.ok(data);
    }
}
