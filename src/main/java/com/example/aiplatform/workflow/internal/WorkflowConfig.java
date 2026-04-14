package com.example.aiplatform.workflow.internal;

import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.savers.postgresql.PostgresSaver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.URI;

/**
 * Конфигурация workflow-модуля.
 *
 * <p>Регистрирует {@link BaseCheckpointSaver} для поддержки механизма pause/resume.
 * Использует {@link PostgresSaver}, что обеспечивает персистентность чекпоинтов
 * между перезапусками приложения и поддержку multi-instance deployments.
 *
 * <p>Таблицы чекпоинтов создаются автоматически ({@code createTables = true}).
 */
@Configuration
class WorkflowConfig {

    @Bean
    BaseCheckpointSaver workflowCheckpointSaver(
            @Value("${spring.datasource.url:jdbc:postgresql://localhost:5432/ai_platform}") String jdbcUrl,
            @Value("${spring.datasource.username:app}") String username,
            @Value("${spring.datasource.password:secret}") String password) throws Exception {

        // jdbc:postgresql://host:port/database → URI parsing (strip "jdbc:" prefix)
        URI uri = URI.create(jdbcUrl.substring("jdbc:".length()));
        String host = uri.getHost();
        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        String database = uri.getPath().replaceFirst("^/", "");

        // Tables/indices are created by Flyway (V11__create_graph_checkpoints.sql);
        // createTables=false avoids "relation already exists" errors on restarts.
        return PostgresSaver.builder()
                .host(host)
                .port(port)
                .user(username)
                .password(password)
                .database(database)
                .createTables(false)
                .build();
    }
}
