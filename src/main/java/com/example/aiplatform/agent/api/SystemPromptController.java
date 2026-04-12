package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.SystemPromptService;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/agents/{agentId}/prompts")
@Tag(name = "System Prompts", description = "Управление системными промптами агента с версионированием")
public class SystemPromptController {

    private final SystemPromptService promptService;

    public SystemPromptController(SystemPromptService promptService) {
        this.promptService = promptService;
    }

    @GetMapping
    @Operation(summary = "Список всех версий системного промпта агента")
    public List<SystemPromptResponse> list(@PathVariable UUID agentId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return promptService.listPrompts(agentId, tenantId).stream()
                .map(SystemPromptResponse::from)
                .toList();
    }

    @GetMapping("/active")
    @Operation(summary = "Получить активный системный промпт агента")
    public SystemPromptResponse getActive(@PathVariable UUID agentId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return promptService.getActivePrompt(agentId, tenantId)
                .map(SystemPromptResponse::from)
                .orElseThrow(() -> com.example.aiplatform.shared.exception.ApiException.notFound(
                        "No active system prompt for agent: " + agentId));
    }

    @GetMapping("/{promptId}")
    @Operation(summary = "Получить версию промпта по ID")
    public SystemPromptResponse get(@PathVariable UUID agentId, @PathVariable UUID promptId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return SystemPromptResponse.from(promptService.getPrompt(promptId, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать системный промпт (версия 1 активируется автоматически)")
    public SystemPromptResponse create(@PathVariable UUID agentId,
                                       @Valid @RequestBody SystemPromptRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return SystemPromptResponse.from(
                promptService.createPrompt(tenantId, agentId, req.name(), req.content())
        );
    }

    @PutMapping("/{promptId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать новую версию промпта (старая остаётся в истории)")
    public SystemPromptResponse update(@PathVariable UUID agentId,
                                       @PathVariable UUID promptId,
                                       @RequestBody SystemPromptRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return SystemPromptResponse.from(
                promptService.updatePrompt(promptId, tenantId, req.name(), req.content())
        );
    }

    @PostMapping("/{promptId}/activate")
    @Operation(summary = "Активировать версию промпта (деактивирует все остальные)")
    public SystemPromptResponse activate(@PathVariable UUID agentId,
                                         @PathVariable UUID promptId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return SystemPromptResponse.from(promptService.activatePrompt(promptId, tenantId));
    }

    @DeleteMapping("/{promptId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить неактивную версию промпта")
    public void delete(@PathVariable UUID agentId, @PathVariable UUID promptId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        promptService.deletePrompt(promptId, tenantId);
    }
}
