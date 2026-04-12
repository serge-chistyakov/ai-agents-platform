package com.example.aiplatform.workflow.api;

import com.example.aiplatform.tenant.api.TenantContextApi;
import com.example.aiplatform.workflow.internal.WorkflowEngine;
import com.example.aiplatform.workflow.internal.WorkflowExecution;
import com.example.aiplatform.workflow.internal.WorkflowExecutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@Tag(name = "Workflow Executions", description = "Запуск и мониторинг воркфлоу")
public class WorkflowExecutionController {

    private final WorkflowEngine workflowEngine;
    private final WorkflowExecutionService executionService;

    public WorkflowExecutionController(WorkflowEngine workflowEngine,
                                       WorkflowExecutionService executionService) {
        this.workflowEngine = workflowEngine;
        this.executionService = executionService;
    }

    @PostMapping("/api/v1/workflows/{workflowId}/execute")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Запустить воркфлоу (асинхронно)")
    public WorkflowExecutionResponse execute(@PathVariable UUID workflowId,
                                             @RequestBody(required = false) WorkflowExecuteRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());

        Map<String, Object> input = new HashMap<>();
        if (req != null) {
            if (req.input() != null) input.put("input", req.input());
            if (req.variables() != null) input.putAll(req.variables());
        }

        WorkflowExecution execution = workflowEngine.startExecution(workflowId, input, tenantId);
        return WorkflowExecutionResponse.from(execution);
    }

    @GetMapping("/api/v1/workflows/{workflowId}/executions")
    @Operation(summary = "Список запусков воркфлоу")
    public List<WorkflowExecutionResponse> listExecutions(@PathVariable UUID workflowId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return executionService.listExecutions(workflowId, tenantId).stream()
                .map(WorkflowExecutionResponse::from)
                .toList();
    }

    @GetMapping("/api/v1/workflows/executions/{executionId}")
    @Operation(summary = "Статус и логи конкретного запуска")
    public WorkflowExecutionResponse getExecution(@PathVariable UUID executionId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        WorkflowExecution execution = executionService.getExecution(executionId, tenantId);
        List<NodeLogResponse> logs = executionService.listLogs(executionId).stream()
                .map(NodeLogResponse::from)
                .toList();
        return WorkflowExecutionResponse.from(execution, logs);
    }

    @PostMapping("/api/v1/workflows/executions/{executionId}/resume")
    @Operation(summary = "Возобновить PAUSED-выполнение с вводом пользователя")
    public WorkflowExecutionResponse resume(@PathVariable UUID executionId,
                                            @RequestBody(required = false) Map<String, String> body) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        String humanInput = body != null ? body.get("input") : null;
        WorkflowExecution execution = workflowEngine.resumeExecution(executionId, humanInput, tenantId);
        return WorkflowExecutionResponse.from(execution);
    }
}
