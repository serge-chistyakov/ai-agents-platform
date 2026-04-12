package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Преобразует стейт, вычисляя SpEL-выражения.
 * Конфигурация: expressions (Map<String, String>: targetKey -&gt; SpEL-выражение на стейте).
 * Каждое выражение вычисляется относительно стейта и записывается в stateKey.
 *
 * Пример: {@code {"expressions": {"summary": "#state['input'].substring(0,100)"}}}
 */
@Component
class TransformNodeFactory implements WorkflowNodeFactory {

    private final ExpressionParser parser = new SpelExpressionParser();

    @Override
    public NodeType supports() { return NodeType.TRANSFORM; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        @SuppressWarnings("unchecked")
        Map<String, String> expressions = def.config() != null
                ? (Map<String, String>) def.config().getOrDefault("expressions", Map.of())
                : Map.of();

        return (state, ctx) -> {
            Map<String, Object> delta = new HashMap<>();
            StandardEvaluationContext evalCtx = new StandardEvaluationContext();
            evalCtx.setVariable("state", state);

            for (Map.Entry<String, String> entry : expressions.entrySet()) {
                Object result = parser.parseExpression(entry.getValue()).getValue(evalCtx);
                delta.put(entry.getKey(), result);
            }
            return delta;
        };
    }
}
