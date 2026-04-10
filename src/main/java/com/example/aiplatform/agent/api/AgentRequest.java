package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.AgentType;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;
import java.util.UUID;

public record AgentRequest(
        @NotBlank String name,
        String description,
        AgentType type,
        UUID modelProviderId,
        String modelName,
        Map<String, Object> modelOptions,
        Boolean ragEnabled
) {}
