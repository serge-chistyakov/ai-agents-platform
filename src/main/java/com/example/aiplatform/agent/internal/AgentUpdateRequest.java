package com.example.aiplatform.agent.internal;

import java.util.Map;

public record AgentUpdateRequest(
        String name,
        String description,
        String modelName,
        Map<String, Object> modelOptions,
        Boolean ragEnabled
) {}
