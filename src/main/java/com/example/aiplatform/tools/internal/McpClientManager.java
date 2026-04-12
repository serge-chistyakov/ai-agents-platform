package com.example.aiplatform.tools.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Управляет подключениями к MCP-серверам.
 * Инициализирует клиентов при старте приложения для включённых серверов.
 */
@Component
@EnableConfigurationProperties(McpServerProperties.class)
public class McpClientManager {

    private static final Logger log = LoggerFactory.getLogger(McpClientManager.class);

    private final McpServerProperties properties;
    private final Map<String, McpSyncClient> clients = new ConcurrentHashMap<>();

    public McpClientManager(McpServerProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    void initialize() {
        for (McpServerProperties.ServerConfig server : properties.getServers()) {
            if (!server.isEnabled()) continue;
            try {
                var transport = HttpClientSseClientTransport.builder(server.getUrl()).build();
                McpSyncClient client = McpClient.sync(transport)
                        .clientInfo(new McpSchema.Implementation("ai-agents-platform", "2.0"))
                        .build();
                client.initialize();
                clients.put(server.getName(), client);
                log.info("MCP server connected: {}", server.getName());
            } catch (Exception e) {
                log.warn("Failed to connect to MCP server '{}' at {}: {}",
                        server.getName(), server.getUrl(), e.getMessage());
            }
        }
    }

    @PreDestroy
    void shutdown() {
        clients.values().forEach(client -> {
            try { client.close(); } catch (Exception ignored) {}
        });
    }

    public List<String> listServers() {
        return List.copyOf(clients.keySet());
    }

    public List<McpServerProperties.ServerConfig> listConfiguredServers() {
        return properties.getServers();
    }

    public List<McpSchema.Tool> listTools(String serverName) {
        McpSyncClient client = clients.get(serverName);
        if (client == null) return List.of();
        try {
            McpSchema.ListToolsResult result = client.listTools(null);
            return result.tools();
        } catch (Exception e) {
            log.error("Failed to list tools from MCP server: {}", serverName, e);
            return List.of();
        }
    }

    /**
     * Вызывает инструмент на MCP-сервере с JSON-аргументами.
     */
    public String callTool(String serverName, String toolName, Map<String, Object> args) {
        McpSyncClient client = clients.get(serverName);
        if (client == null) {
            return "{\"error\":\"MCP server not connected: " + serverName + "\"}";
        }
        try {
            McpSchema.CallToolResult result = client.callTool(
                    new McpSchema.CallToolRequest(toolName, args));
            if (result.content().isEmpty()) return "{}";
            var first = result.content().get(0);
            if (first instanceof McpSchema.TextContent text) {
                return text.text();
            }
            return new ObjectMapper().writeValueAsString(result.content());
        } catch (Exception e) {
            log.error("MCP tool call failed: server={} tool={}", serverName, toolName, e);
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    public boolean isConnected(String serverName) {
        return clients.containsKey(serverName);
    }
}
