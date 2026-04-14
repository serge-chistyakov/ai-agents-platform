package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.chat.api.ChatFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Вызывает LLM через агента платформы.
 * Конфигурация: agentId (UUID), promptTemplate (с ${key} плейсхолдерами),
 *               outputKey (default "response").
 */
@Component
class LlmNodeFactory implements WorkflowNodeFactory {

    private final ChatFacade chatFacade;

    LlmNodeFactory(ChatFacade chatFacade) {
        this.chatFacade = chatFacade;
    }

    @Override
    public NodeType supports() { return NodeType.LLM; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        String promptTemplate = def.configString("promptTemplate",
                def.configString("inputKey", "${input}"));
        String outputKey = def.configString("outputKey", "response");

        return state -> {
            String prompt = interpolate(promptTemplate, state.data());
            String response = chatFacade.chat(agentId, prompt, tenantId);
            return Map.of(outputKey, response);
        };
    }

    private String interpolate(String template, Map<String, Object> state) {
        String result = template;
        for (Map.Entry<String, Object> entry : state.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}",
                    entry.getValue() == null ? "" : entry.getValue().toString());
        }
        return result;
    }
}
