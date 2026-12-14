package com.reasonix.agent.controller;

import com.reasonix.agent.domain.dto.ApiResponse;
import com.reasonix.agent.domain.dto.ModelConfigRequest;
import com.reasonix.agent.domain.entity.ModelProviderConfig;
import com.reasonix.agent.service.ModelConfigService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/models")
public class ModelConfigController {

    private final ModelConfigService modelConfigService;

    public ModelConfigController(ModelConfigService modelConfigService) {
        this.modelConfigService = modelConfigService;
    }

    @GetMapping
    public ApiResponse<List<ModelProviderConfig>> list() {
        return ApiResponse.ok(modelConfigService.listAll());
    }

    @PostMapping
    public ApiResponse<ModelProviderConfig> create(@Valid @RequestBody ModelConfigRequest req) {
        return ApiResponse.ok("模型配置已保存", modelConfigService.create(req));
    }

    @PutMapping("/{id}")
    public ApiResponse<ModelProviderConfig> update(@PathVariable Long id,
                                                   @Valid @RequestBody ModelConfigRequest req) {
        return ApiResponse.ok("模型配置已更新", modelConfigService.update(id, req));
    }

    @PostMapping("/{id}/default")
    public ApiResponse<Void> setDefault(@PathVariable Long id) {
        modelConfigService.setDefault(id);
        return ApiResponse.ok("已切换默认模型", null);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        modelConfigService.delete(id);
        return ApiResponse.ok("模型配置已删除", null);
    }
}
