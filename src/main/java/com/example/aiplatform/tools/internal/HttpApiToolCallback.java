package com.example.aiplatform.tools.internal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * ToolCallback для HTTP_API типа инструментов.
 * Выполняет HTTP-запрос к сконфигурированному эндпоинту.
 */
class HttpApiToolCallback implements ToolCallback {

    private static final Logger log = LoggerFactory.getLogger(HttpApiToolCallback.class);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ToolDefinition toolDefinition;
    private final String url;
    private final String method;
    private final Map<String, String> headers;

    HttpApiToolCallback(ToolDef toolDef) {
        Map<String, Object> def = toolDef.getDefinition();
        this.url = (String) def.getOrDefault("url", "");
        this.method = ((String) def.getOrDefault("method", "POST")).toUpperCase();

        @SuppressWarnings("unchecked")
        Map<String, String> hdrs = (Map<String, String>) def.getOrDefault("headers", Map.of());
        this.headers = hdrs;

        String inputSchema = def.containsKey("inputSchema")
                ? toJson(def.get("inputSchema"))
                : "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}";

        this.toolDefinition = ToolDefinition.builder()
                .name(toolDef.getName())
                .description(toolDef.getDescription())
                .inputSchema(inputSchema)
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return toolDefinition;
    }

    @Override
    public String call(String toolInput) {
        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json");

            headers.forEach(reqBuilder::header);

            HttpRequest.BodyPublisher body = "GET".equals(method)
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(toolInput);

            HttpRequest request = reqBuilder.method(method, body).build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());

            log.debug("HTTP tool call: {} {} -> {}", method, url, response.statusCode());
            return response.body();
        } catch (IOException | InterruptedException e) {
            log.error("HTTP tool call failed: {} {}", method, url, e);
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    private static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
