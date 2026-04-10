package com.example.aiplatform.agent.internal;

/**
 * Kafka-событие для кросс-инстансной инвалидации Caffeine-кэша.
 * Топик: {@code cache.invalidation}.
 */
public record CacheInvalidationEvent(
        String cacheName,   // "chatModels" | "agentConfig" | "agentTools"
        String key          // ключ для evict
) {}
