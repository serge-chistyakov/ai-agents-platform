package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.KnowledgeBase;

import java.time.OffsetDateTime;
import java.util.UUID;

public record KnowledgeBaseResponse(
        UUID id,
        UUID tenantId,
        String name,
        String description,
        String embeddingModel,
        boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static KnowledgeBaseResponse from(KnowledgeBase kb) {
        return new KnowledgeBaseResponse(
                kb.getId(), kb.getTenantId(), kb.getName(), kb.getDescription(),
                kb.getEmbeddingModel(), kb.isActive(), kb.getCreatedAt(), kb.getUpdatedAt()
        );
    }
}
