package com.example.aiplatform.tools.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ToolDefService {

    private final ToolDefRepository toolDefRepository;
    private final AgentToolRepository agentToolRepository;
    private final DynamicToolRegistry toolRegistry;

    public ToolDefService(ToolDefRepository toolDefRepository,
                          AgentToolRepository agentToolRepository,
                          DynamicToolRegistry toolRegistry) {
        this.toolDefRepository = toolDefRepository;
        this.agentToolRepository = agentToolRepository;
        this.toolRegistry = toolRegistry;
    }

    public List<ToolDef> listTools(UUID tenantId) {
        return toolDefRepository.findAllByTenantIdAndIsActiveTrue(tenantId);
    }

    public ToolDef getTool(UUID toolId, UUID tenantId) {
        return toolDefRepository.findByIdAndTenantId(toolId, tenantId)
                .filter(ToolDef::isActive)
                .orElseThrow(() -> ApiException.notFound("Tool not found: " + toolId));
    }

    @Transactional
    public ToolDef createTool(UUID tenantId, String name, String description,
                              ToolType type, Map<String, Object> definition) {
        return toolDefRepository.save(new ToolDef(tenantId, name, description, type, definition));
    }

    @Transactional
    public ToolDef updateTool(UUID toolId, UUID tenantId, String name, String description,
                              Map<String, Object> definition) {
        ToolDef tool = getTool(toolId, tenantId);
        if (name != null) tool.setName(name);
        if (description != null) tool.setDescription(description);
        if (definition != null) tool.setDefinition(definition);
        return toolDefRepository.save(tool);
    }

    @Transactional
    public void deleteTool(UUID toolId, UUID tenantId) {
        ToolDef tool = getTool(toolId, tenantId);
        tool.setActive(false);
        toolDefRepository.save(tool);
    }

    @Transactional
    public void attachTool(UUID agentId, UUID toolId, UUID tenantId) {
        ToolDef tool = getTool(toolId, tenantId);
        AgentToolId id = new AgentToolId(agentId, toolId);
        if (!agentToolRepository.existsById(id)) {
            agentToolRepository.save(new AgentTool(id, tool));
            toolRegistry.evictCache(agentId, tenantId);
        }
    }

    @Transactional
    public void detachTool(UUID agentId, UUID toolId, UUID tenantId) {
        AgentToolId id = new AgentToolId(agentId, toolId);
        agentToolRepository.deleteById(id);
        toolRegistry.evictCache(agentId, tenantId);
    }

    public List<ToolDef> listAgentTools(UUID agentId) {
        return agentToolRepository.findByAgentId(agentId).stream()
                .map(AgentTool::getTool)
                .toList();
    }
}
