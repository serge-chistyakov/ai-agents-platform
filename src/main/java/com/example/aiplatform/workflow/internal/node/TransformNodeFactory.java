package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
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
 * Конфигурация: expressions (Map&lt;String, String&gt;: targetKey → SpEL-выражение).
 *
 * Пример: {@code {"expressions": {"summary": "#state['input'].substring(0,100)"}}}
 */
@Component
class TransformNodeFactory implements WorkflowNodeFactory {

    private final ExpressionParser parser = new SpelExpressionParser();

    @Override
    public NodeType supports() { return NodeType.TRANSFORM; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        @SuppressWarnings("unchecked")
        Map<String, String> expressions = def.config() != null
                ? (Map<String, String>) def.config().getOrDefault("expressions", Map.of())
                : Map.of();

        return state -> {
            Map<String, Object> delta = new HashMap<>();
            StandardEvaluationContext evalCtx = new StandardEvaluationContext();
            evalCtx.setVariable("state", state.data());
            for (Map.Entry<String, String> entry : expressions.entrySet()) {
                Object result = parser.parseExpression(entry.getValue()).getValue(evalCtx);
                delta.put(entry.getKey(), result);
            }
            return delta;
        };
    }
}
