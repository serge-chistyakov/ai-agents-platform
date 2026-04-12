package com.example.aiplatform.agent.api;

import org.springframework.ai.chat.model.ChatModel;

import java.util.UUID;

/**
 * Публичное представление агента для межмодульного взаимодействия.
 * Содержит всё, что нужно модулю {@code chat} для работы с агентом.
 */
public record AgentView(
        UUID id,
        String modelName,
        boolean ragEnabled,
        UUID systemPromptId,
        String systemPromptContent,
        UUID knowledgeBaseId,
        ChatModel chatModel
) {}
