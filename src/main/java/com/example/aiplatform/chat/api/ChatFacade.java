package com.example.aiplatform.chat.api;

import com.example.aiplatform.agent.api.AgentFacade;
import com.example.aiplatform.agent.api.AgentView;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Публичный фасад модуля Chat для использования из других модулей (workflow).
 * Предоставляет однократный (stateless) вызов LLM без сохранения истории.
 */
@Service
public class ChatFacade {

    private final AgentFacade agentFacade;

    public ChatFacade(AgentFacade agentFacade) {
        this.agentFacade = agentFacade;
    }

    /**
     * Однократный вызов LLM через агента без сохранения истории разговора.
     * Используется в workflow-узлах (LLM, CLASSIFIER, AGENT).
     *
     * @param agentId  идентификатор агента с настроенным провайдером
     * @param message  текст запроса
     * @param tenantId текущий тенант
     * @return текст ответа LLM
     */
    public String chat(UUID agentId, String message, UUID tenantId) {
        AgentView view = agentFacade.getAgentView(agentId, tenantId);
        return ChatClient.builder(view.chatModel())
                .build()
                .prompt()
                .user(message)
                .call()
                .content();
    }
}
