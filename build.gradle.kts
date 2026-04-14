plugins {
    java
    id("org.springframework.boot") version "3.5.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
    maven { url = uri("https://repo.spring.io/milestone") }
    maven { url = uri("https://repo.spring.io/snapshot") }
    maven { url = uri("https://maven.aliyun.com/repository/public") }
}

val springAiVersion = "1.1.2"
val springAiAlibabaVersion = "1.1.2.0"
val springModulithVersion = "1.3.0"

dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:${springAiVersion}")
        mavenBom("com.alibaba.cloud.ai:spring-ai-alibaba-bom:${springAiAlibabaVersion}")
        mavenBom("org.springframework.modulith:spring-modulith-bom:${springModulithVersion}")
    }
}

dependencies {
    // === Spring Modulith ===
    implementation("org.springframework.modulith:spring-modulith-starter-core")
    implementation("org.springframework.modulith:spring-modulith-events-kafka")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")

    // === Spring AI Alibaba: Graph Core (StateGraph, CompiledGraph, NodeAction) ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-graph-core:${springAiAlibabaVersion}")
    // === Spring AI Alibaba Agent Framework (ReactAgent, SupervisorAgent, etc.) ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-agent-framework:${springAiAlibabaVersion}")
    // === Spring AI Alibaba Studio (pre-built chat UI + agent runner endpoints) ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-studio:${springAiAlibabaVersion}") {
        // Exclude dashscope transitive dep (version mismatch); we pull it via the BOM
        exclude(group = "com.alibaba.cloud.ai", module = "spring-ai-alibaba-starter-dashscope")
    }

    // === LLM Providers ===
    implementation("com.alibaba.cloud.ai:spring-ai-alibaba-starter-dashscope:${springAiAlibabaVersion}")
    implementation("org.springframework.ai:spring-ai-starter-model-openai")
    implementation("org.springframework.ai:spring-ai-starter-model-anthropic")
    implementation("org.springframework.ai:spring-ai-starter-model-ollama")

    // === Chat Memory (JDBC) ===
    implementation("org.springframework.ai:spring-ai-starter-model-chat-memory-repository-jdbc")

    // === RAG: pgvector + Advisor ===
    implementation("org.springframework.ai:spring-ai-starter-vector-store-pgvector")
    implementation("org.springframework.ai:spring-ai-advisors-vector-store")

    // === MCP Client ===
    implementation("org.springframework.ai:spring-ai-starter-mcp-client")

    // === Spring Boot Starters ===
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-cache")

    // === Kafka ===
    implementation("org.springframework.kafka:spring-kafka")

    // === Database ===
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // === Cache ===
    implementation("com.github.ben-manes.caffeine:caffeine")

    // === JWT ===
    implementation("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")

    // === Observability ===
    implementation("io.micrometer:micrometer-registry-prometheus")
    // Distributed tracing → OTLP (for spring-ai-alibaba-admin / Loongcollector)
    implementation("io.micrometer:micrometer-tracing-bridge-otel")
    implementation("io.opentelemetry:opentelemetry-exporter-otlp")
    // Structured JSON logging
    implementation("net.logstash.logback:logstash-logback-encoder:8.0")

    // === API Docs ===
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.6")

    // === Test ===
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.kafka:spring-kafka-test") {
        // Kafka pulls in kafka_2.13 which depends on jackson-module-scala.
        // The Scala Jackson module is auto-discovered and registered on the Spring ObjectMapper,
        // causing Hibernate JSONB deserialization to produce Scala maps instead of Java maps.
        exclude(group = "com.fasterxml.jackson.module", module = "jackson-module-scala_2.13")
    }
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:kafka")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.wiremock:wiremock-standalone:3.6.0")
    testImplementation("org.awaitility:awaitility:4.2.2")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
