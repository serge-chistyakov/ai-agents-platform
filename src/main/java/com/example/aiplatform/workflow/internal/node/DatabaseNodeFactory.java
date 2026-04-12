package com.example.aiplatform.workflow.internal.node;

import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Выполняет SQL-запрос через JdbcTemplate.
 * Конфигурация: query (SQL с именованными плейсхолдерами?),
 *               params (Map<String, String> : paramName -&gt; SpEL-выражение на стейте),
 *               outputKey (default "dbResult").
 * Результат: List&lt;Map&lt;String,Object&gt;&gt; (queryForList) или число изменённых строк.
 */
@Component
class DatabaseNodeFactory implements WorkflowNodeFactory {

    private final JdbcTemplate jdbcTemplate;
    private final ExpressionParser parser = new SpelExpressionParser();

    DatabaseNodeFactory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public NodeType supports() { return NodeType.DATABASE; }

    @Override
    public WorkflowNodeAction create(NodeDefinition def, UUID tenantId) {
        String query = def.configString("query");
        String outputKey = def.configString("outputKey", "dbResult");
        @SuppressWarnings("unchecked")
        Map<String, String> paramExpressions = def.config() != null
                ? (Map<String, String>) def.config().getOrDefault("params", Map.of())
                : Map.of();

        return (state, ctx) -> {
            StandardEvaluationContext evalCtx = new StandardEvaluationContext();
            evalCtx.setVariable("state", state);

            Object[] params = paramExpressions.values().stream()
                    .map(expr -> parser.parseExpression(expr).getValue(evalCtx))
                    .toArray();

            Object result;
            String upper = query.trim().toUpperCase();
            if (upper.startsWith("SELECT")) {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(query, params);
                result = rows;
            } else {
                int updated = jdbcTemplate.update(query, params);
                result = updated;
            }
            return Map.of(outputKey, result);
        };
    }
}
