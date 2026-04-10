package com.example.aiplatform.agent.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Двухуровневая инвалидация кэша:
 * 1. Локальная — через Spring {@link EventListener} (в рамках одного инстанса).
 * 2. Кросс-инстансная — через Kafka-топик {@code cache.invalidation}
 *    (все инстансы слушают с уникальным groupId, чтобы получал каждый).
 */
@Component
public class CacheInvalidationListener {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationListener.class);
    private static final String TOPIC = "cache.invalidation";

    private final CacheManager cacheManager;
    private final KafkaTemplate<String, CacheInvalidationEvent> kafkaTemplate;

    public CacheInvalidationListener(CacheManager cacheManager,
                                     KafkaTemplate<String, CacheInvalidationEvent> kafkaTemplate) {
        this.cacheManager = cacheManager;
        this.kafkaTemplate = kafkaTemplate;
    }

    /** Локальная инвалидация + рассылка в Kafka для других инстансов. */
    @EventListener
    public void onAgentConfigUpdated(AgentConfigUpdatedEvent event) {
        String agentKey = event.agentCacheKey();
        evictLocal("agentConfig", agentKey);

        // Рассылаем в Kafka для других инстансов
        kafkaTemplate.send(TOPIC, new CacheInvalidationEvent("agentConfig", agentKey));

        log.debug("Published cache invalidation: cache=agentConfig, key={}", agentKey);
    }

    /**
     * Кросс-инстансная инвалидация.
     * groupId содержит случайный UUID → каждый инстанс получает сообщение независимо.
     * (groupId задаётся через SpEL из {@code application.yml})
     */
    @KafkaListener(
            topics = TOPIC,
            groupId = "#{T(java.util.UUID).randomUUID().toString()}"
    )
    public void onKafkaCacheInvalidation(CacheInvalidationEvent event) {
        evictLocal(event.cacheName(), event.key());
        log.debug("Received cache invalidation from Kafka: cache={}, key={}",
                event.cacheName(), event.key());
    }

    private void evictLocal(String cacheName, String key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.evict(key);
            log.debug("Evicted local cache: cache={}, key={}", cacheName, key);
        }
    }
}
