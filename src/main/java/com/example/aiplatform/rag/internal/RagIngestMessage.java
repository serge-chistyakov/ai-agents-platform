package com.example.aiplatform.rag.internal;

import java.util.UUID;

/**
 * Сообщение в Kafka-топик rag.ingest для асинхронной индексации документа.
 */
public record RagIngestMessage(
        UUID tenantId,
        UUID kbId,
        UUID documentId,
        String documentName,
        String content,
        String contentType
) {}
