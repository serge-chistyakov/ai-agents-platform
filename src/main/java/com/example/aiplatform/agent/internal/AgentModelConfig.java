package com.example.aiplatform.agent.internal;

import java.util.UUID;

/**
 * Конфигурация модели агента — передаётся в ChatModelRegistry для создания ChatModel.
 */
public record AgentModelConfig(
        UUID modelProviderId,
        String modelName,
        Double temperature,
        Integer maxTokens
) {
    /** Ключ кэша — уникален на пару провайдер+модель. */
    public String cacheKey() {
        return modelProviderId + ":" + modelName;
    }
}
