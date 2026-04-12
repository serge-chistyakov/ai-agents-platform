package com.example.aiplatform.rag.internal;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Ручная конфигурация PgVectorStore и EmbeddingModel.
 * PgVectorStoreAutoConfiguration исключена в application.yml.
 */
@Configuration
class VectorStoreConfig {

    @Bean
    EmbeddingModel embeddingModel(
            @Value("${spring.ai.openai.api-key:sk-dev-placeholder}") String apiKey,
            @Value("${spring.ai.openai.base-url:https://api.openai.com}") String baseUrl) {
        OpenAiApi api = OpenAiApi.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .build();
        return new OpenAiEmbeddingModel(api);
    }

    @Bean
    PgVectorStore pgVectorStore(JdbcTemplate jdbcTemplate, EmbeddingModel embeddingModel) {
        return PgVectorStore.builder(jdbcTemplate, embeddingModel)
                .dimensions(1536)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.IVFFLAT)
                .initializeSchema(false)   // таблица создаётся Flyway (V7)
                .build();
    }
}
