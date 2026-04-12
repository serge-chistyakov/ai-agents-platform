package com.example.aiplatform.tools.api;

import com.example.aiplatform.tenant.api.TenantContextApi;
import com.example.aiplatform.tools.internal.ToolDefService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tools")
@Tag(name = "Tools", description = "Управление инструментами агентов")
public class ToolController {

    private final ToolDefService toolService;

    public ToolController(ToolDefService toolService) {
        this.toolService = toolService;
    }

    @GetMapping
    @Operation(summary = "Список инструментов тенанта")
    public List<ToolResponse> list() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return toolService.listTools(tenantId).stream()
                .map(ToolResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить инструмент по ID")
    public ToolResponse get(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ToolResponse.from(toolService.getTool(id, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать инструмент")
    public ToolResponse create(@Valid @RequestBody ToolRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        Map<String, Object> definition = req.definition() != null ? req.definition() : Map.of();
        return ToolResponse.from(
                toolService.createTool(tenantId, req.name(), req.description(), req.type(), definition));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить инструмент")
    public ToolResponse update(@PathVariable UUID id, @RequestBody ToolRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ToolResponse.from(
                toolService.updateTool(id, tenantId, req.name(), req.description(), req.definition()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить инструмент (soft delete)")
    public void delete(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        toolService.deleteTool(id, tenantId);
    }
}
