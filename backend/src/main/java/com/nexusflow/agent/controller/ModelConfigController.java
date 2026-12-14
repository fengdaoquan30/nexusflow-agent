package com.nexusflow.agent.controller;

import com.nexusflow.agent.domain.dto.ApiResponse;
import com.nexusflow.agent.domain.dto.ModelConfigRequest;
import com.nexusflow.agent.domain.entity.ModelProviderConfig;
import com.nexusflow.agent.service.ModelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "5. 多模型路由配置", description = "管理 OpenAI / DeepSeek / 通义千问 / 自定义中转站与本地演示模式热切换")
@RestController
@RequestMapping("/api/models")
public class ModelConfigController {

    private final ModelConfigService modelConfigService;

    public ModelConfigController(ModelConfigService modelConfigService) {
        this.modelConfigService = modelConfigService;
    }

    @Operation(summary = "获取全部模型配置（密钥自动脱敏）")
    @GetMapping
    public ApiResponse<List<ModelProviderConfig>> list() {
        return ApiResponse.ok(modelConfigService.listAll());
    }

    @Operation(summary = "新增模型提供商配置")
    @PostMapping
    public ApiResponse<ModelProviderConfig> create(@Valid @RequestBody ModelConfigRequest req) {
        return ApiResponse.ok("模型配置已保存", modelConfigService.create(req));
    }

    @Operation(summary = "更新指定模型配置")
    @PutMapping("/{id}")
    public ApiResponse<ModelProviderConfig> update(@PathVariable Long id,
                                                   @Valid @RequestBody ModelConfigRequest req) {
        return ApiResponse.ok("模型配置已更新", modelConfigService.update(id, req));
    }

    @Operation(summary = "切换平台默认对话模型")
    @PostMapping("/{id}/default")
    public ApiResponse<Void> setDefault(@PathVariable Long id) {
        modelConfigService.setDefault(id);
        return ApiResponse.ok("已切换默认模型", null);
    }

    @Operation(summary = "删除指定模型配置")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        modelConfigService.delete(id);
        return ApiResponse.ok("模型配置已删除", null);
    }
}
