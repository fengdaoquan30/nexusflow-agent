package com.reasonix.agent.controller;

import com.reasonix.agent.domain.dto.ApiResponse;
import com.reasonix.agent.domain.dto.ToolDescriptor;
import com.reasonix.agent.tool.ToolRegistry;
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

@RestController
@RequestMapping("/api/tools")
@RequiredArgsConstructor
public class ToolController {

    private final ToolRegistry toolRegistry;

    @GetMapping
    public ApiResponse<List<ToolDescriptor>> listTools() {
        return ApiResponse.ok(toolRegistry.listDescriptors());
    }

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
