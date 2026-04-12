package com.example.aiplatform.tools.api;

import com.example.aiplatform.tools.internal.McpClientManager;
import com.example.aiplatform.tools.internal.McpServerProperties;
import io.modelcontextprotocol.spec.McpSchema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/mcp")
@Tag(name = "MCP", description = "Model Context Protocol — управление серверами инструментов")
public class McpController {

    private final McpClientManager mcpManager;

    public McpController(McpClientManager mcpManager) {
        this.mcpManager = mcpManager;
    }

    @GetMapping("/servers")
    @Operation(summary = "Список сконфигурированных MCP-серверов")
    public List<ServerInfo> listServers() {
        return mcpManager.listConfiguredServers().stream()
                .map(s -> new ServerInfo(
                        s.getName(), s.getUrl(), s.isEnabled(),
                        mcpManager.isConnected(s.getName())))
                .toList();
    }

    @GetMapping("/servers/{name}/tools")
    @Operation(summary = "Список инструментов MCP-сервера")
    public List<McpSchema.Tool> listTools(@PathVariable String name) {
        return mcpManager.listTools(name);
    }

    public record ServerInfo(String name, String url, boolean enabled, boolean connected) {}
}
