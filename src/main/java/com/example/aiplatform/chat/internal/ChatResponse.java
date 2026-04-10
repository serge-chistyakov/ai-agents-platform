package com.example.aiplatform.chat.internal;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ChatResponse(
        UUID conversationId,
        UUID messageId,
        String content,
        String model,
        OffsetDateTime createdAt
) {
    public ChatResponse(UUID conversationId, UUID messageId, String content, String model) {
        this(conversationId, messageId, content, model, OffsetDateTime.now());
    }
}
