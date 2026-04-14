package com.example.aiplatform.chat;

import com.example.aiplatform.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

class ChatApiIntegrationTest extends AbstractIntegrationTest {

    private UUID agentId;

    @BeforeEach
    void setup() {
        wireMock.stubFor(post(urlPathEqualTo("/v1/chat/completions"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(openAiChatResponse("Hello! I am a test AI assistant."))));
        agentId = createTestAgent();
    }

    @Test
    void chatReturnsAssistantMessage() {
        var request = Map.of("agentId", agentId.toString(), "message", "Hello, what can you do?");

        ResponseEntity<Map<String, Object>> response = rest.exchange(
                "/api/v1/chat/completions", HttpMethod.POST,
                new HttpEntity<>(request, jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().get("content")).isEqualTo("Hello! I am a test AI assistant.");
        assertThat(response.getBody().get("conversationId")).isNotNull();
    }

    @Test
    void conversationIsCreatedAndListable() {
        var request = Map.of("agentId", agentId.toString(), "message", "First message");

        ResponseEntity<Map<String, Object>> chatResp = rest.exchange(
                "/api/v1/chat/completions", HttpMethod.POST,
                new HttpEntity<>(request, jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(chatResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        String conversationId = chatResp.getBody().get("conversationId").toString();

        ResponseEntity<List<Map<String, Object>>> listResp = rest.exchange(
                "/api/v1/conversations", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
        assertThat(listResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listResp.getBody())
                .extracting(m -> m.get("id").toString())
                .contains(conversationId);
    }

    @Test
    void continuingConversationSendsHistory() {
        ResponseEntity<Map<String, Object>> first = rest.exchange(
                "/api/v1/chat/completions", HttpMethod.POST,
                new HttpEntity<>(Map.of("agentId", agentId.toString(), "message", "Remember 42"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        String conversationId = first.getBody().get("conversationId").toString();

        wireMock.stubFor(post(urlPathEqualTo("/v1/chat/completions"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(openAiChatResponse("The number was 42."))));

        ResponseEntity<Map<String, Object>> second = rest.exchange(
                "/api/v1/chat/completions", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "agentId", agentId.toString(),
                        "conversationId", conversationId,
                        "message", "What number?"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});

        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getBody().get("conversationId").toString()).isEqualTo(conversationId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private UUID createTestAgent() {
        ResponseEntity<Map<String, Object>> providerResp = rest.exchange(
                "/api/v1/model-providers", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", "Test OpenAI " + UUID.randomUUID(),
                        "type", "OPENAI",
                        "apiKey", "sk-test-key",
                        "baseUrl", "http://localhost:" + wireMockPort(),
                        "defaultModel", "gpt-4o"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(providerResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String providerId = providerResp.getBody().get("id").toString();

        ResponseEntity<Map<String, Object>> agentResp = rest.exchange(
                "/api/v1/agents", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", "Test Agent " + UUID.randomUUID(),
                        "type", "CHATBOT",
                        "modelProviderId", providerId,
                        "modelName", "gpt-4o"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(agentResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(agentResp.getBody().get("id").toString());
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private String openAiChatResponse(String content) {
        return """
                {"id":"chatcmpl-test","object":"chat.completion","created":1234567890,
                 "model":"gpt-4o",
                 "choices":[{"index":0,"message":{"role":"assistant","content":"%s"},"finish_reason":"stop"}],
                 "usage":{"prompt_tokens":10,"completion_tokens":8,"total_tokens":18}}
                """.formatted(content);
    }
}
