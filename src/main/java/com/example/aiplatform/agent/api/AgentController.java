package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.*;
import com.example.aiplatform.shared.exception.ApiException;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController("platformAgentController")
@RequestMapping("/api/v1/agents")
@Tag(name = "Agents", description = "Управление агентами")
public class AgentController {

    private final AgentConfigService agentService;
    private final ModelProviderService providerService;

    public AgentController(AgentConfigService agentService,
                           ModelProviderService providerService) {
        this.agentService = agentService;
        this.providerService = providerService;
    }

    @GetMapping
    @Operation(summary = "Список агентов тенанта")
    public List<AgentResponse> list() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return agentService.listAgents(tenantId).stream()
                .map(AgentResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить агента по ID")
    public AgentResponse get(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return AgentResponse.from(agentService.getAgent(id, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать агента")
    public AgentResponse create(@Valid @RequestBody AgentRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());

        ModelProvider provider = null;
        if (req.modelProviderId() != null) {
            provider = providerService.getProvider(req.modelProviderId(), tenantId);
        }

        Agent agent = agentService.createAgent(
                tenantId, req.name(), req.description(),
                req.type() != null ? req.type() : AgentType.CHATBOT,
                provider, req.modelName()
        );

        if (req.modelOptions() != null) {
            agent.setModelOptions(req.modelOptions());
        }
        if (req.ragEnabled() != null) {
            agent.setRagEnabled(req.ragEnabled());
        }

        return AgentResponse.from(agent);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить конфигурацию агента")
    public AgentResponse update(@PathVariable UUID id,
                                @RequestBody AgentRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        AgentUpdateRequest updateReq = new AgentUpdateRequest(
                req.name(), req.description(), req.modelName(),
                req.modelOptions(), req.ragEnabled()
        );
        return AgentResponse.from(agentService.updateAgent(id, tenantId, updateReq));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить агента (soft delete)")
    public void delete(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        agentService.deleteAgent(id, tenantId);
    }

    @PostMapping("/{id}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Клонировать агента")
    public AgentResponse clone(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        Agent source = agentService.getAgent(id, tenantId);
        Agent clone = agentService.createAgent(
                tenantId,
                source.getName() + " (copy)",
                source.getDescription(),
                source.getType(),
                source.getModelProvider(),
                source.getModelName()
        );
        clone.setModelOptions(source.getModelOptions());
        clone.setRagEnabled(source.isRagEnabled());
        return AgentResponse.from(clone);
    }
}
