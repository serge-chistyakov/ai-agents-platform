package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.ModelProvider;
import com.example.aiplatform.agent.internal.ProviderType;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ModelProviderResponse(
        UUID id,
        String name,
        ProviderType type,
        String baseUrl,
        String defaultModel,
        boolean isActive,
        OffsetDateTime createdAt
) {
    public static ModelProviderResponse from(ModelProvider p) {
        return new ModelProviderResponse(
                p.getId(), p.getName(), p.getType(),
                p.getBaseUrl(), p.getDefaultModel(),
                p.isActive(), p.getCreatedAt()
        );
    }
}
