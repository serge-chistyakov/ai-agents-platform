package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.SystemPrompt;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SystemPromptResponse(
        UUID id,
        UUID agentId,
        String name,
        String content,
        int version,
        boolean active,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static SystemPromptResponse from(SystemPrompt p) {
        return new SystemPromptResponse(
                p.getId(), p.getAgentId(), p.getName(), p.getContent(),
                p.getVersion(), p.isActive(), p.getCreatedAt(), p.getUpdatedAt()
        );
    }
}
