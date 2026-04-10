package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.Agent;
import com.example.aiplatform.agent.internal.AgentConfigService;
import com.example.aiplatform.agent.internal.ChatModelRegistry;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Публичный фасад модуля agent.
 * Единственная точка входа для других модулей (chat, workflow) в модуль agent.
 */
@Service
public class AgentFacade {

    private final AgentConfigService agentConfigService;
    private final ChatModelRegistry modelRegistry;

    public AgentFacade(AgentConfigService agentConfigService, ChatModelRegistry modelRegistry) {
        this.agentConfigService = agentConfigService;
        this.modelRegistry = modelRegistry;
    }

    /**
     * Возвращает агрегированное представление агента: конфигурацию + готовую ChatModel.
     */
    public AgentView getAgentView(UUID agentId, UUID tenantId) {
        Agent agent = agentConfigService.getAgent(agentId, tenantId);
        ChatModel chatModel = modelRegistry.resolve(agentConfigService.resolveModelConfig(agent));
        return new AgentView(
                agent.getId(),
                agent.getModelName(),
                agent.isRagEnabled(),
                agent.getSystemPromptId(),
                agent.getKnowledgeBaseId(),
                chatModel
        );
    }
}
