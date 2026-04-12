package com.example.aiplatform.tools.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.Map;

/**
 * ToolCallback для MCP-инструментов.
 */
class McpToolCallback implements ToolCallback {

    private static final Logger log = LoggerFactory.getLogger(McpToolCallback.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ToolDefinition toolDefinition;
    private final McpClientManager mcpManager;
    private final String serverName;
    private final String mcpToolName;

    McpToolCallback(ToolDef toolDef, McpClientManager mcpManager) {
        this.mcpManager = mcpManager;
        Map<String, Object> def = toolDef.getDefinition();
        this.serverName = (String) def.getOrDefault("server", "");
        this.mcpToolName = (String) def.getOrDefault("toolName", toolDef.getName());

        this.toolDefinition = ToolDefinition.builder()
                .name(toolDef.getName())
                .description(toolDef.getDescription())
                .inputSchema("{\"type\":\"object\"}")
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return toolDefinition;
    }

    @Override
    public String call(String toolInput) {
        try {
            Map<String, Object> args = MAPPER.readValue(toolInput,
                    new TypeReference<Map<String, Object>>() {});
            return mcpManager.callTool(serverName, mcpToolName, args);
        } catch (Exception e) {
            log.error("MCP tool callback failed: server={} tool={}", serverName, mcpToolName, e);
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }
}
