package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.UUID;

/**
 * Выполняет HTTP-запрос к внешнему REST API.
 * Конфигурация: url, method (default GET), body (optional template), outputKey (default "httpResponse").
 * В шаблоне body поддерживается замена {@code ${key}} на значения из стейта.
 */
@Component
class HttpCallNodeFactory implements WorkflowNodeFactory {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    HttpCallNodeFactory(RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    @Override
    public NodeType supports() { return NodeType.HTTP_CALL; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        String url = def.configString("url");
        String method = def.configString("method", "GET").toUpperCase();
        String bodyTemplate = def.configString("body");
        String outputKey = def.configString("outputKey", "httpResponse");

        return state -> {
            Map<String, Object> data = state.data();
            String resolvedUrl = interpolate(url, data);
            String resolvedBody = bodyTemplate != null ? interpolate(bodyTemplate, data) : null;

            RestClient.RequestBodySpec spec = restClient
                    .method(HttpMethod.valueOf(method))
                    .uri(resolvedUrl);

            String responseBody;
            if (resolvedBody != null) {
                responseBody = spec
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body(resolvedBody)
                        .retrieve()
                        .body(String.class);
            } else {
                responseBody = restClient
                        .method(HttpMethod.valueOf(method))
                        .uri(resolvedUrl)
                        .retrieve()
                        .body(String.class);
            }

            Object parsed;
            try {
                parsed = objectMapper.readValue(responseBody, Object.class);
            } catch (Exception e) {
                parsed = responseBody;
            }
            return Map.of(outputKey, parsed != null ? parsed : "");
        };
    }

    private String interpolate(String template, Map<String, Object> state) {
        if (template == null) return null;
        String result = template;
        for (Map.Entry<String, Object> entry : state.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}",
                    entry.getValue() == null ? "" : entry.getValue().toString());
        }
        return result;
    }
}
