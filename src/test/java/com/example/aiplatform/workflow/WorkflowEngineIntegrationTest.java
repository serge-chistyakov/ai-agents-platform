package com.example.aiplatform.workflow;

import com.example.aiplatform.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class WorkflowEngineIntegrationTest extends AbstractIntegrationTest {

    @Test
    void transformWorkflowCompletesWithOutputState() {
        Map<String, Object> definition = Map.of(
                "startNodeId", "upper",
                "nodes", List.of(Map.of(
                        "id", "upper", "type", "TRANSFORM",
                        "config", Map.of("expressions", Map.of("result", "#state['input'].toUpperCase()")))),
                "edges", List.of(Map.of("from", "upper", "to", "__END__")));

        UUID workflowId = createWorkflow("TRANSFORM test", definition);

        ResponseEntity<Map<String, Object>> execResp = rest.exchange(
                "/api/v1/workflows/" + workflowId + "/execute", HttpMethod.POST,
                new HttpEntity<>(Map.of("input", Map.of("input", "hello world")), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(execResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String executionId = execResp.getBody().get("id").toString();

        await().atMost(20, SECONDS).untilAsserted(() -> {
            ResponseEntity<Map<String, Object>> statusResp = rest.exchange(
                    "/api/v1/workflows/executions/" + executionId, HttpMethod.GET, null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            assertThat(statusResp.getBody().get("status")).isEqualTo("COMPLETED");
        });

        ResponseEntity<Map<String, Object>> finalResp = rest.exchange(
                "/api/v1/workflows/executions/" + executionId, HttpMethod.GET, null,
                new ParameterizedTypeReference<Map<String, Object>>() {});
        @SuppressWarnings("unchecked")
        Map<String, Object> output = (Map<String, Object>) finalResp.getBody().get("output");
        assertThat(output).containsEntry("result", "HELLO WORLD");
    }

    @Test
    void executionListShowsCreatedExecution() {
        UUID workflowId = createWorkflow("noop workflow", Map.of(
                "startNodeId", "noop",
                "nodes", List.of(Map.of("id", "noop", "type", "TRANSFORM",
                        "config", Map.of("expressions", Map.of()))),
                "edges", List.of(Map.of("from", "noop", "to", "__END__"))));

        rest.exchange(
                "/api/v1/workflows/" + workflowId + "/execute", HttpMethod.POST,
                new HttpEntity<>(Map.of("input", Map.of()), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});

        ResponseEntity<List<Map<String, Object>>> listResp = rest.exchange(
                "/api/v1/workflows/" + workflowId + "/executions", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<Map<String, Object>>>() {});
        assertThat(listResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(listResp.getBody()).isNotEmpty();
    }

    @Test
    void mermaidDiagramEndpointReturnsMermaidContent() {
        UUID workflowId = createWorkflow("diagram test", Map.of(
                "startNodeId", "t1",
                "nodes", List.of(Map.of("id", "t1", "type", "TRANSFORM",
                        "config", Map.of("expressions", Map.of("out", "'ok'")))),
                "edges", List.of(Map.of("from", "t1", "to", "__END__"))));

        ResponseEntity<Map<String, Object>> resp = rest.exchange(
                "/api/v1/workflows/" + workflowId + "/diagram", HttpMethod.GET, null,
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        String content = resp.getBody().get("content").toString();
        assertThat(content).contains("flowchart");
        assertThat(content).contains("t1");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private UUID createWorkflow(String name, Map<String, Object> definition) {
        ResponseEntity<Map<String, Object>> resp = rest.exchange(
                "/api/v1/workflows", HttpMethod.POST,
                new HttpEntity<>(Map.of(
                        "name", name + " " + UUID.randomUUID(),
                        "description", "Integration test workflow",
                        "definition", definition), jsonHeaders()),
                new ParameterizedTypeReference<Map<String, Object>>() {});
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(resp.getBody().get("id").toString());
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }
}
