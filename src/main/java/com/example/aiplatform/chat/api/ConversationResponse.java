package com.example.aiplatform.chat.api;

import com.example.aiplatform.chat.internal.Conversation;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        UUID agentId,
        UUID userId,
        String title,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public static ConversationResponse from(Conversation c) {
        return new ConversationResponse(
                c.getId(), c.getAgentId(), c.getUserId(),
                c.getTitle(), c.getCreatedAt(), c.getUpdatedAt()
        );
    }
}
