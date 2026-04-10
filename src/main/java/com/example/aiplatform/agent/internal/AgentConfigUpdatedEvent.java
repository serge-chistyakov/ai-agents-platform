package com.example.aiplatform.agent.internal;

import java.util.UUID;

/**
 * Spring Application Event — публикуется при обновлении конфигурации агента.
 * Используется для локальной инвалидации кэша и как источник для Kafka-события.
 */
public record AgentConfigUpdatedEvent(UUID agentId, UUID tenantId) {

    /** Ключ для инвалидации кэша {@code agentConfig}. */
    public String agentCacheKey() {
        return agentId + ":" + tenantId;
    }
}
