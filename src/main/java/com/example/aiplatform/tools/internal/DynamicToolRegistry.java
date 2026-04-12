package com.example.aiplatform.tools.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Резолвит список ToolCallback для агента по его ID.
 * Результат кэшируется в Caffeine (cache "agentTools", TTL 2 мин).
 */
@Service
public class DynamicToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(DynamicToolRegistry.class);

    private final AgentToolRepository agentToolRepository;
    private final McpClientManager mcpClientManager;

    public DynamicToolRegistry(AgentToolRepository agentToolRepository,
                               McpClientManager mcpClientManager) {
        this.agentToolRepository = agentToolRepository;
        this.mcpClientManager = mcpClientManager;
    }

    /**
     * Возвращает список ToolCallback для агента. Результат кэшируется.
     */
    @Cacheable(value = "agentTools", key = "#agentId + ':' + #tenantId")
    public List<ToolCallback> resolveTools(UUID agentId, UUID tenantId) {
        List<AgentTool> agentTools = agentToolRepository.findByAgentId(agentId);

        return agentTools.stream()
                .map(at -> buildCallback(at.getTool()))
                .toList();
    }

    @CacheEvict(value = "agentTools", key = "#agentId + ':' + #tenantId")
    public void evictCache(UUID agentId, UUID tenantId) {
        log.debug("Evicted agentTools cache for agent={}", agentId);
    }

    private ToolCallback buildCallback(ToolDef toolDef) {
        return switch (toolDef.getType()) {
            case HTTP_API -> new HttpApiToolCallback(toolDef);
            case MCP -> new McpToolCallback(toolDef, mcpClientManager);
            case FUNCTION -> {
                log.warn("FUNCTION tool type not yet implemented: {}", toolDef.getName());
                yield new HttpApiToolCallback(toolDef); // fallback
            }
        };
    }
}
