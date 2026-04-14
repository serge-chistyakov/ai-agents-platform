package com.example.aiplatform.workflow.api;

import com.example.aiplatform.tenant.api.TenantContextApi;
import com.example.aiplatform.workflow.internal.WorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workflows")
@Tag(name = "Workflows", description = "Управление воркфлоу")
public class WorkflowController {

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping
    @Operation(summary = "Список воркфлоу тенанта")
    public List<WorkflowResponse> list() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return workflowService.listWorkflows(tenantId).stream()
                .map(WorkflowResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить воркфлоу по ID")
    public WorkflowResponse get(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return WorkflowResponse.from(workflowService.getWorkflow(id, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать воркфлоу")
    public WorkflowResponse create(@Valid @RequestBody WorkflowRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return WorkflowResponse.from(
                workflowService.createWorkflow(tenantId, req.name(), req.description(), req.definition())
        );
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить воркфлоу (создаёт новую версию)")
    public WorkflowResponse update(@PathVariable UUID id, @RequestBody WorkflowRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return WorkflowResponse.from(
                workflowService.updateWorkflow(id, tenantId, req.name(), req.description(), req.definition())
        );
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить воркфлоу")
    public void delete(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        workflowService.deleteWorkflow(id, tenantId);
    }

    @GetMapping("/{id}/diagram")
    @Operation(summary = "Получить Mermaid-диаграмму воркфлоу, сгенерированную из StateGraph")
    public java.util.Map<String, String> diagram(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        String content = workflowService.getMermaidDiagram(id, tenantId);
        return java.util.Map.of("content", content);
    }
}
