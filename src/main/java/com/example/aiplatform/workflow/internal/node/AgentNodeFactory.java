package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.chat.api.ChatFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Вызывает агента платформы как вложенный узел воркфлоу.
 * Конфигурация: agentId (UUID), inputKey (default "input"), outputKey (default "agentResponse").
 * По функциональности аналогичен LLM, но явно моделирует вызов агента
 * (с его инструментами, RAG и системным промптом).
 */
@Component
class AgentNodeFactory implements WorkflowNodeFactory {

    private final ChatFacade chatFacade;

    AgentNodeFactory(ChatFacade chatFacade) {
        this.chatFacade = chatFacade;
    }

    @Override
    public NodeType supports() { return NodeType.AGENT; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        String inputKey = def.configString("inputKey", "input");
        String outputKey = def.configString("outputKey", "agentResponse");

        return (state, ctx) -> {
            String message = state.getOrDefault(inputKey, "").toString();
            String response = chatFacade.chat(agentId, message, tenantId);
            return Map.of(outputKey, response);
        };
    }
}
