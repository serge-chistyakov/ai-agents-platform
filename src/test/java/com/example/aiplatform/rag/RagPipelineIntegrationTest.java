package com.example.aiplatform.rag;

import com.example.aiplatform.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class RagPipelineIntegrationTest extends AbstractIntegrationTest {

    private UUID kbId;

    @BeforeEach
    void setup() {
        wireMock.stubFor(post(urlPathEqualTo("/v1/embeddings"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(embeddingResponse())));
        kbId = createKnowledgeBase();
    }

    @Test
    void ingestDocumentAndQueryReturnsResults() {
        // 1. Ingest
        ResponseEntity<Map<String, Object>> ingestResp = rest.exchange(
                "/api/v1/knowledge-bases/" + kbId + "/documents", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", "Spring AI Guide",
                        "content", "Spring AI is a framework for building AI applications with Spring Boot.",
                        "contentType", "text/plain"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(ingestResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String docId = ingestResp.getBody().get("id").toString();

        // 2. Wait for Kafka consumer → INDEXED
        await().atMost(30, SECONDS).untilAsserted(() -> {
            ResponseEntity<Map<String, Object>> docResp = rest.exchange(
                    "/api/v1/knowledge-bases/" + kbId + "/documents/" + docId,
                    HttpMethod.GET, null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            assertThat(docResp.getBody().get("status")).isEqualTo("INDEXED");
        });

        // 3. Query — POST with body (controller uses @PostMapping("/query"))
        ResponseEntity<Map<String, Object>> queryResp = rest.exchange(
                "/api/v1/knowledge-bases/" + kbId + "/documents/query",
                HttpMethod.POST,
                new HttpEntity<>(Map.of("query", "What is Spring AI", "topK", 5), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(queryResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<Object> results = (List<Object>) queryResp.getBody().get("results");
        assertThat(results).isNotEmpty();
    }

    @Test
    void documentListReflectsIngestion() {
        rest.exchange(
                "/api/v1/knowledge-bases/" + kbId + "/documents", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", "Test Doc",
                        "content", "Some test content.",
                        "contentType", "text/plain"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});

        ResponseEntity<List<Map<String, Object>>> listResp = rest.exchange(
                "/api/v1/knowledge-bases/" + kbId + "/documents",
                HttpMethod.GET, null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
        assertThat(listResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listResp.getBody()).isNotEmpty();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private UUID createKnowledgeBase() {
        ResponseEntity<Map<String, Object>> resp = rest.exchange(
                "/api/v1/knowledge-bases", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", "Test KB " + UUID.randomUUID(),
                        "description", "Integration test knowledge base"), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(resp.getBody().get("id").toString());
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private String embeddingResponse() {
        String vector = IntStream.range(0, 1536)
                .mapToObj(i -> "0.001")
                .collect(Collectors.joining(",", "[", "]"));
        return """
                {"object":"list","data":[{"object":"embedding","index":0,"embedding":%s}],
                 "model":"text-embedding-ada-002","usage":{"prompt_tokens":5,"total_tokens":5}}
                """.formatted(vector);
    }
}
