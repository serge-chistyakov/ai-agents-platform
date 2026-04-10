package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.Agent;
import com.example.aiplatform.agent.internal.AgentType;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record AgentResponse(
        UUID id,
        String name,
        String description,
        AgentType type,
        UUID modelProviderId,
        String providerName,
        String modelName,
        Map<String, Object> modelOptions,
        boolean ragEnabled,
        boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static AgentResponse from(Agent a) {
        return new AgentResponse(
                a.getId(),
                a.getName(),
                a.getDescription(),
                a.getType(),
                a.getModelProvider() != null ? a.getModelProvider().getId() : null,
                a.getModelProvider() != null ? a.getModelProvider().getName() : null,
                a.getModelName(),
                a.getModelOptions(),
                a.isRagEnabled(),
                a.isActive(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
