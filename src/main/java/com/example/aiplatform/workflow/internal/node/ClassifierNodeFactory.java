package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.chat.api.ChatFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Классифицирует входной текст по категориям через LLM.
 * Конфигурация: agentId (UUID), categories (List&lt;String&gt;),
 *               inputKey (default "input"), outputKey (default "category").
 * Возвращает одну из категорий (нижний регистр) или "unknown".
 */
@Component
class ClassifierNodeFactory implements WorkflowNodeFactory {

    private final ChatFacade chatFacade;

    ClassifierNodeFactory(ChatFacade chatFacade) {
        this.chatFacade = chatFacade;
    }

    @Override
    public NodeType supports() { return NodeType.CLASSIFIER; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        UUID agentId = UUID.fromString(def.configString("agentId"));
        @SuppressWarnings("unchecked")
        List<String> categories = def.config() != null
                ? (List<String>) def.config().getOrDefault("categories", List.of())
                : List.of();
        String inputKey = def.configString("inputKey", "input");
        String outputKey = def.configString("outputKey", "category");

        return (state, ctx) -> {
            String input = state.getOrDefault(inputKey, "").toString();
            String prompt = buildClassificationPrompt(input, categories);
            String raw = chatFacade.chat(agentId, prompt, tenantId);

            String category = parseCategory(raw.trim().toLowerCase(), categories);
            return Map.of(outputKey, category);
        };
    }

    private String buildClassificationPrompt(String input, List<String> categories) {
        return "Classify the following text into exactly one of these categories: "
                + String.join(", ", categories)
                + ".\nRespond with only the category name, nothing else.\n\nText: " + input;
    }

    private String parseCategory(String response, List<String> categories) {
        for (String cat : categories) {
            if (response.contains(cat.toLowerCase())) return cat.toLowerCase();
        }
        return "unknown";
    }
}
