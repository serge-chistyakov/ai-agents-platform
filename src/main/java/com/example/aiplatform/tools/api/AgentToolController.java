package com.example.aiplatform.tools.api;

import com.example.aiplatform.tenant.api.TenantContextApi;
import com.example.aiplatform.tools.internal.ToolDefService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/agents/{agentId}/tools")
@Tag(name = "Agent Tools", description = "Привязка инструментов к агентам")
public class AgentToolController {

    private final ToolDefService toolService;

    public AgentToolController(ToolDefService toolService) {
        this.toolService = toolService;
    }

    @GetMapping
    @Operation(summary = "Список инструментов агента")
    public List<ToolResponse> list(@PathVariable UUID agentId) {
        return toolService.listAgentTools(agentId).stream()
                .map(ToolResponse::from)
                .toList();
    }

    @PostMapping("/{toolId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Привязать инструмент к агенту")
    public void attach(@PathVariable UUID agentId, @PathVariable UUID toolId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        toolService.attachTool(agentId, toolId, tenantId);
    }

    @DeleteMapping("/{toolId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Отвязать инструмент от агента")
    public void detach(@PathVariable UUID agentId, @PathVariable UUID toolId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        toolService.detachTool(agentId, toolId, tenantId);
    }
}
