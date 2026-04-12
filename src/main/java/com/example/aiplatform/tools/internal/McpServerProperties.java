package com.example.aiplatform.tools.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Map;

/**
 * Конфигурация MCP-серверов из application.yml.
 * Пример:
 * <pre>
 * app:
 *   mcp:
 *     servers:
 *       - name: filesystem
 *         url: http://localhost:3000/sse
 *         enabled: true
 * </pre>
 */
@ConfigurationProperties(prefix = "app.mcp")
public class McpServerProperties {

    private List<ServerConfig> servers = List.of();

    public List<ServerConfig> getServers() { return servers; }
    public void setServers(List<ServerConfig> servers) { this.servers = servers; }

    public static class ServerConfig {
        private String name;
        private String url;
        private boolean enabled = true;
        private Map<String, String> headers = Map.of();

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Map<String, String> getHeaders() { return headers; }
        public void setHeaders(Map<String, String> headers) { this.headers = headers; }
    }
}
