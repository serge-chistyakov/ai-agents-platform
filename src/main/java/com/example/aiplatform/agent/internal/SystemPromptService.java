package com.example.aiplatform.agent.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SystemPromptService {

    private final SystemPromptRepository promptRepository;
    private final AgentRepository agentRepository;

    public SystemPromptService(SystemPromptRepository promptRepository,
                                AgentRepository agentRepository) {
        this.promptRepository = promptRepository;
        this.agentRepository = agentRepository;
    }

    public List<SystemPrompt> listPrompts(UUID agentId, UUID tenantId) {
        verifyAgentAccess(agentId, tenantId);
        return promptRepository.findAllByAgentIdAndTenantIdOrderByVersionDesc(agentId, tenantId);
    }

    public SystemPrompt getPrompt(UUID promptId, UUID tenantId) {
        return promptRepository.findByIdAndTenantId(promptId, tenantId)
                .orElseThrow(() -> ApiException.notFound("System prompt not found: " + promptId));
    }

    public Optional<SystemPrompt> getActivePrompt(UUID agentId, UUID tenantId) {
        return promptRepository.findByAgentIdAndTenantIdAndIsActiveTrue(agentId, tenantId);
    }

    /**
     * Создаёт новый системный промпт.
     * Первый промпт для агента получает версию 1 и активируется автоматически.
     * Последующие создаются с версией max+1, но НЕ активируются автоматически.
     */
    @Transactional
    public SystemPrompt createPrompt(UUID tenantId, UUID agentId, String name, String content) {
        verifyAgentAccess(agentId, tenantId);

        int nextVersion = promptRepository
                .findTopByAgentIdAndTenantIdOrderByVersionDesc(agentId, tenantId)
                .map(p -> p.getVersion() + 1)
                .orElse(1);

        SystemPrompt prompt = new SystemPrompt(tenantId, agentId, name, content, nextVersion);

        if (nextVersion == 1) {
            // Первый промпт активируется автоматически
            prompt.setActive(true);
            SystemPrompt saved = promptRepository.save(prompt);
            linkPromptToAgent(agentId, tenantId, saved.getId());
            return saved;
        } else {
            prompt.setActive(false);
            return promptRepository.save(prompt);
        }
    }

    /**
     * Создаёт новую версию существующего промпта (инкрементирует version).
     * Новая версия НЕ активируется автоматически.
     */
    @Transactional
    public SystemPrompt updatePrompt(UUID promptId, UUID tenantId, String name, String content) {
        SystemPrompt existing = getPrompt(promptId, tenantId);

        int nextVersion = promptRepository
                .findTopByAgentIdAndTenantIdOrderByVersionDesc(existing.getAgentId(), tenantId)
                .map(p -> p.getVersion() + 1)
                .orElse(existing.getVersion() + 1);

        SystemPrompt newVersion = new SystemPrompt(
                tenantId, existing.getAgentId(),
                name != null ? name : existing.getName(),
                content != null ? content : existing.getContent(),
                nextVersion
        );
        newVersion.setActive(false);
        return promptRepository.save(newVersion);
    }

    /**
     * Активирует указанный промпт и деактивирует все остальные для этого агента.
     */
    @Transactional
    public SystemPrompt activatePrompt(UUID promptId, UUID tenantId) {
        SystemPrompt prompt = getPrompt(promptId, tenantId);
        promptRepository.deactivateAllForAgent(prompt.getAgentId(), tenantId);
        prompt.setActive(true);
        SystemPrompt saved = promptRepository.save(prompt);
        linkPromptToAgent(prompt.getAgentId(), tenantId, saved.getId());
        return saved;
    }

    @Transactional
    public void deletePrompt(UUID promptId, UUID tenantId) {
        SystemPrompt prompt = getPrompt(promptId, tenantId);
        if (prompt.isActive()) {
            throw ApiException.conflict(
                    "Cannot delete active prompt. Activate another version first.");
        }
        promptRepository.delete(prompt);
    }

    /** Возвращает content активного промпта для агента, или null если промпт не назначен. */
    public String resolveContent(UUID agentId, UUID tenantId) {
        if (agentId == null) return null;
        return promptRepository.findByAgentIdAndTenantIdAndIsActiveTrue(agentId, tenantId)
                .map(SystemPrompt::getContent)
                .orElse(null);
    }

    private void verifyAgentAccess(UUID agentId, UUID tenantId) {
        agentRepository.findByIdAndTenantId(agentId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Agent not found: " + agentId));
    }

    private void linkPromptToAgent(UUID agentId, UUID tenantId, UUID promptId) {
        agentRepository.findByIdAndTenantId(agentId, tenantId).ifPresent(agent -> {
            agent.setSystemPromptId(promptId);
            agentRepository.save(agent);
        });
    }
}
