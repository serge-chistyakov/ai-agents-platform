package com.example.aiplatform.agent.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AgentConfigService {

    private final AgentRepository agentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public AgentConfigService(AgentRepository agentRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.agentRepository = agentRepository;
        this.eventPublisher = eventPublisher;
    }

    @Cacheable(value = "agentConfig", key = "#agentId + ':' + #tenantId")
    public Agent getAgent(UUID agentId, UUID tenantId) {
        return agentRepository.findByIdAndTenantId(agentId, tenantId)
                .filter(Agent::isActive)
                .orElseThrow(() -> ApiException.notFound("Agent not found: " + agentId));
    }

    public List<Agent> listAgents(UUID tenantId) {
        return agentRepository.findAllByTenantIdAndIsActiveTrue(tenantId);
    }

    public Agent findByName(String name, UUID tenantId) {
        return agentRepository.findByNameAndTenantIdAndIsActiveTrue(name, tenantId)
                .orElseThrow(() -> ApiException.notFound("Agent not found: " + name));
    }

    @Transactional
    public Agent createAgent(UUID tenantId, String name, String description,
                             AgentType type, ModelProvider provider, String modelName) {
        Agent agent = new Agent(tenantId, name);
        agent.setDescription(description);
        agent.setType(type);
        agent.setModelProvider(provider);
        agent.setModelName(modelName);
        return agentRepository.save(agent);
    }

    @Transactional
    @CacheEvict(value = "agentConfig", key = "#agentId + ':' + #tenantId")
    public Agent updateAgent(UUID agentId, UUID tenantId, AgentUpdateRequest req) {
        Agent agent = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Agent not found: " + agentId));

        if (req.name() != null) agent.setName(req.name());
        if (req.description() != null) agent.setDescription(req.description());
        if (req.modelName() != null) agent.setModelName(req.modelName());
        if (req.modelOptions() != null) agent.setModelOptions(req.modelOptions());
        if (req.ragEnabled() != null) agent.setRagEnabled(req.ragEnabled());

        Agent saved = agentRepository.save(agent);

        // Публикуем событие для кросс-инстансной инвалидации кэша через Kafka
        eventPublisher.publishEvent(new AgentConfigUpdatedEvent(agentId, tenantId));

        return saved;
    }

    @Transactional
    @CacheEvict(value = "agentConfig", key = "#agentId + ':' + #tenantId")
    public void deleteAgent(UUID agentId, UUID tenantId) {
        Agent agent = agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Agent not found: " + agentId));
        agent.setActive(false);
        agentRepository.save(agent);
        eventPublisher.publishEvent(new AgentConfigUpdatedEvent(agentId, tenantId));
    }

    /** Строит AgentModelConfig из данных агента для передачи в ChatModelRegistry. */
    public AgentModelConfig resolveModelConfig(Agent agent) {
        if (agent.getModelProvider() == null) {
            throw new IllegalStateException("Agent " + agent.getId() + " has no model provider configured");
        }

        Double temperature = null;
        Integer maxTokens = null;
        var opts = agent.getModelOptions();
        if (opts != null) {
            if (opts.get("temperature") instanceof Number n) temperature = n.doubleValue();
            if (opts.get("max_tokens") instanceof Number n) maxTokens = n.intValue();
        }

        return new AgentModelConfig(
                agent.getModelProvider().getId(),
                agent.getModelName() != null
                        ? agent.getModelName()
                        : agent.getModelProvider().getDefaultModel(),
                temperature,
                maxTokens
        );
    }
}
