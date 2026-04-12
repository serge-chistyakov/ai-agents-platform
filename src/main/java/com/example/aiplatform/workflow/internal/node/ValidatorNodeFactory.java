package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Валидирует поля стейта по правилам.
 * Конфигурация: rules (List of {key, required (bool), type (string|number|boolean)}),
 *               outputKey (default "valid"), errorsKey (default "validationErrors").
 */
@Component
class ValidatorNodeFactory implements WorkflowNodeFactory {

    @Override
    public NodeType supports() { return NodeType.VALIDATOR; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rules = def.config() != null
                ? (List<Map<String, Object>>) def.config().getOrDefault("rules", List.of())
                : List.of();
        String outputKey = def.configString("outputKey", "valid");
        String errorsKey = def.configString("errorsKey", "validationErrors");

        return (state, ctx) -> {
            List<String> errors = new ArrayList<>();
            for (Map<String, Object> rule : rules) {
                String key = (String) rule.get("key");
                boolean required = Boolean.TRUE.equals(rule.get("required"));
                String type = (String) rule.getOrDefault("type", "string");

                Object value = state.get(key);
                if (required && value == null) {
                    errors.add("Required field missing: " + key);
                    continue;
                }
                if (value != null) {
                    switch (type) {
                        case "number" -> {
                            if (!(value instanceof Number)) errors.add("Field '" + key + "' must be a number");
                        }
                        case "boolean" -> {
                            if (!(value instanceof Boolean)) errors.add("Field '" + key + "' must be a boolean");
                        }
                    }
                }
            }
            boolean valid = errors.isEmpty();
            return Map.of(outputKey, valid, errorsKey, errors);
        };
    }
}
