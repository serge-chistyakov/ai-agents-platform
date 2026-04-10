package com.example.aiplatform.chat.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.UUID;

public record ChatRequest(
        @NotNull UUID agentId,
        UUID conversationId,       // null → создать новый диалог
        @NotBlank String message,
        Map<String, Object> metadata
) {}
