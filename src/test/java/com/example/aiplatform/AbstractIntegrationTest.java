package com.example.aiplatform;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class for integration tests.
 *
 * <p>Starts PostgreSQL (pgvector) + Kafka TestContainers once per JVM session.
 * WireMock intercepts HTTP calls to OpenAI (chat completions + embeddings).
 *
 * <p>Spring context is cached across all subclasses sharing the same configuration.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(Http11RestClientConfig.class)
public abstract class AbstractIntegrationTest {

    // ── TestContainers (Singleton pattern) ───────────────────────────────────
    // Containers are started once per JVM and shared across all test classes.
    // Ryuk handles cleanup on JVM exit. Do NOT use @Container here to avoid
    // each subclass stopping the container after its own tests.

    static final PostgreSQLContainer<?> postgres;
    static final KafkaContainer kafka;

    static {
        postgres = new PostgreSQLContainer<>("pgvector/pgvector:pg16")
                .withDatabaseName("ai_platform_test")
                .withUsername("test")
                .withPassword("test")
                .withInitScript("init-test.sql");
        postgres.start();

        kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.0"));
        kafka.start();
    }

    // ── WireMock (OpenAI proxy) ───────────────────────────────────────────────

    /**
     * Single WireMock instance shared across all test classes.
     * Started in static initializer so the port is available for @DynamicPropertySource.
     */
    protected static final WireMockServer wireMock;

    static {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
    }

    @BeforeAll
    static void resetWireMock() {
        wireMock.resetAll();
    }

    // ── Spring properties ─────────────────────────────────────────────────────

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",      postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        // EmbeddingModel (VectorStoreConfig) uses spring.ai.openai.base-url
        registry.add("spring.ai.openai.base-url",
                () -> "http://localhost:" + wireMock.port());
    }

    // ── Injected helpers ──────────────────────────────────────────────────────

    @Autowired
    protected TestRestTemplate rest;

    /** WireMock port, needed to configure ModelProvider.baseUrl in tests. */
    protected int wireMockPort() {
        return wireMock.port();
    }
}
