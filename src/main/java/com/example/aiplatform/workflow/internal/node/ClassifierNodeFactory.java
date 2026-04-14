package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.aiplatform.agent.api.AgentFacade;
import com.example.aiplatform.agent.api.AgentView;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Классифицирует входной текст по категориям через {@link ReactAgent} без инструментов.
 *
 * <p>Системный промпт жёстко ограничивает LLM: ответить только названием одной категории.
 * Из ответа парсится первое совпадение с известной категорией; иначе возвращается "unknown".
 *
 * <p>Конфигурация: {@code agentId} (UUID), {@code categories} (List&lt;String&gt;),
 * {@code inputKey} (default "input"), {@code outputKey} (default "category").
 */
@Component
class ClassifierNodeFactory implements WorkflowNodeFactory {

    private final AgentFacade agentFacade;

    ClassifierNodeFactory(AgentFacade agentFacade) {
        this.agentFacade = agentFacade;
    }

    @Override
    public NodeType supports() { return NodeType.CLASSIFIER; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        @SuppressWarnings("unchecked")
        List<String> categories = def.config() != null
                ? (List<String>) def.config().getOrDefault("categories", List.of())
                : List.of();
        String inputKey = def.configString("inputKey", "input");
        String outputKey = def.configString("outputKey", "category");

        return state -> {
            String input = state.data().getOrDefault(inputKey, "").toString();

            AgentView view = agentFacade.getAgentView(agentId, tenantId);
            String systemPrompt = buildSystemPrompt(categories);

            ReactAgent agent = ReactAgent.builder()
                    .model(view.chatModel())
                    .systemPrompt(systemPrompt)
                    .build();

            AssistantMessage response = agent.call(input);
            String category = parseCategory(
                    response.getText() != null ? response.getText().trim().toLowerCase() : "",
                    categories);
            return Map.of(outputKey, category);
        };
    }

    private String buildSystemPrompt(List<String> categories) {
        return "You are a text classifier. Classify the user's message into exactly one of these categories: "
                + String.join(", ", categories)
                + ". Respond with only the category name in lowercase, nothing else.";
    }

    private String parseCategory(String response, List<String> categories) {
        for (String cat : categories) {
            if (response.contains(cat.toLowerCase())) return cat.toLowerCase();
        }
        return "unknown";
    }
}
