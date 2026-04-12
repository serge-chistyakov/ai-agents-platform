package com.example.aiplatform.tools.api;

import com.example.aiplatform.tools.internal.DynamicToolRegistry;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Публичный фасад модуля Tools.
 * Используется модулем {@code chat} для получения инструментов агента.
 */
@Service
public class ToolFacade {

    private final DynamicToolRegistry toolRegistry;

    public ToolFacade(DynamicToolRegistry toolRegistry) {
        this.toolRegistry = toolRegistry;
    }

    /**
     * Возвращает список ToolCallback для агента.
     * Пустой список — у агента нет инструментов.
     */
    public List<ToolCallback> getToolsForAgent(UUID agentId, UUID tenantId) {
        return toolRegistry.resolveTools(agentId, tenantId);
    }
}
