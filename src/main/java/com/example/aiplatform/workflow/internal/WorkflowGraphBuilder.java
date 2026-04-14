package com.example.aiplatform.workflow.internal;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.GraphLifecycleListener;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.example.aiplatform.workflow.internal.definition.EdgeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;
import com.example.aiplatform.workflow.internal.node.WorkflowNodeFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Строит {@link CompiledGraph} из {@link WorkflowDefinition} с помощью Spring AI Alibaba StateGraph.
 *
 * <p>Правила маршрутизации:
 * <ul>
 *   <li>Рёбра без условий → {@code addEdge}
 *   <li>Хотя бы одно условное ребро → {@code addConditionalEdges} с SpEL-роутером
 *   <li>Узел типа HUMAN_FEEDBACK → регистрируется в {@code interruptsAfter},
 *       граф прерывается ПОСЛЕ выполнения узла
 * </ul>
 */
@Component
class WorkflowGraphBuilder {

    private static final Logger log = LoggerFactory.getLogger(WorkflowGraphBuilder.class);
    private static final String DEFAULT_EDGE_KEY = "__default__";

    private final Map<NodeType, WorkflowNodeFactory> factories;
    private final ExpressionParser spelParser = new SpelExpressionParser();

    WorkflowGraphBuilder(List<WorkflowNodeFactory> factoryList) {
        this.factories = factoryList.stream()
                .collect(Collectors.toMap(WorkflowNodeFactory::supports, f -> f));
    }

    /**
     * Создаёт {@link StateGraph} для данного воркфлоу (без компиляции).
     *
     * <p>Используется как для построения исполняемого графа через {@link #build},
     * так и для генерации диаграмм через {@code StateGraph.getGraph(GraphRepresentation.Type.MERMAID)}.
     *
     * @param def      определение графа из БД
     * @param tenantId тенант (передаётся в фабрики)
     */
    StateGraph buildStateGraph(WorkflowDefinition def, UUID tenantId) throws GraphStateException {
        StateGraph graph = new StateGraph();

        for (NodeDefinition nodeDef : def.nodes()) {
            WorkflowNodeFactory factory = factories.get(nodeDef.type());
            if (factory == null) {
                throw new IllegalStateException(
                        "No WorkflowNodeFactory registered for node type: " + nodeDef.type());
            }
            NodeAction action = factory.create(nodeDef, tenantId);
            graph.addNode(nodeDef.id(), AsyncNodeAction.node_async(action));
        }

        graph.addEdge(StateGraph.START, def.startNodeId());

        for (NodeDefinition nodeDef : def.nodes()) {
            buildEdgesForNode(graph, def, nodeDef.id());
        }

        return graph;
    }

    /**
     * Создаёт и компилирует {@link CompiledGraph} для данного воркфлоу.
     *
     * @param def              определение графа из БД
     * @param tenantId         тенант (передаётся в фабрики)
     * @param listener         слушатель жизненного цикла (для логирования узлов)
     * @param checkpointSaver  хранилище чекпоинтов (для поддержки pause/resume)
     */
    CompiledGraph build(WorkflowDefinition def,
                        UUID tenantId,
                        GraphLifecycleListener listener,
                        BaseCheckpointSaver checkpointSaver) throws GraphStateException {

        StateGraph graph = buildStateGraph(def, tenantId);

        Set<String> humanFeedbackNodes = def.nodes().stream()
                .filter(n -> n.type() == NodeType.HUMAN_FEEDBACK)
                .map(NodeDefinition::id)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        CompileConfig compileConfig = CompileConfig.builder()
                .withLifecycleListener(listener)
                .interruptsAfter(humanFeedbackNodes)
                .saverConfig(SaverConfig.builder().register(checkpointSaver).build())
                .build();

        log.debug("Compiled StateGraph with {} nodes, {} human-feedback interrupts",
                def.nodes().size(), humanFeedbackNodes.size());
        return graph.compile(compileConfig);
    }

    // ── Внутренние методы ──────────────────────────────────────────────────────

    private void buildEdgesForNode(StateGraph graph, WorkflowDefinition def,
                                   String nodeId) throws GraphStateException {
        List<EdgeDefinition> edges = def.edgesFrom(nodeId);

        if (edges.isEmpty()) {
            graph.addEdge(nodeId, StateGraph.END);
            return;
        }

        List<EdgeDefinition> conditional   = edges.stream().filter(EdgeDefinition::isConditional).toList();
        List<EdgeDefinition> unconditional = edges.stream().filter(e -> !e.isConditional()).toList();

        if (conditional.isEmpty()) {
            // Только безусловные рёбра
            List<String> targets = unconditional.stream()
                    .map(e -> normalizeEnd(e.to()))
                    .toList();
            if (targets.size() == 1) {
                graph.addEdge(nodeId, targets.get(0));
            } else {
                // Fan-out (параллельные ветки)
                graph.addEdge(nodeId, targets);
            }
        } else {
            // Есть условные рёбра — используем EdgeAction
            buildConditionalEdges(graph, nodeId, conditional, unconditional);
        }
    }

    /**
     * Строит {@code addConditionalEdges} для узла с условными рёбрами.
     * EdgeAction вычисляет SpEL-условия по порядку и возвращает ключ целевого узла.
     * Безусловное ребро становится fallback-маршрутом под ключом {@value DEFAULT_EDGE_KEY}.
     */
    private void buildConditionalEdges(StateGraph graph, String nodeId,
                                       List<EdgeDefinition> conditional,
                                       List<EdgeDefinition> unconditional) throws GraphStateException {
        // mapping: ключ → имя целевого узла
        Map<String, String> mapping = new LinkedHashMap<>();
        for (EdgeDefinition e : conditional) {
            String target = normalizeEnd(e.to());
            mapping.put(target, target);
        }
        String fallback = unconditional.isEmpty()
                ? StateGraph.END
                : normalizeEnd(unconditional.get(0).to());
        mapping.put(DEFAULT_EDGE_KEY, fallback);

        // Фиксируем список для захвата в лямбду
        List<EdgeDefinition> condEdges = List.copyOf(conditional);

        EdgeAction edgeAction = state -> {
            Map<String, Object> data = state.data();
            for (EdgeDefinition e : condEdges) {
                if (evaluateSpel(e.condition(), data)) {
                    return normalizeEnd(e.to());
                }
            }
            return DEFAULT_EDGE_KEY;
        };

        graph.addConditionalEdges(nodeId, AsyncEdgeAction.edge_async(edgeAction), mapping);
    }

    private String normalizeEnd(String nodeId) {
        return "__END__".equals(nodeId) ? StateGraph.END : nodeId;
    }

    private boolean evaluateSpel(String condition, Map<String, Object> state) {
        try {
            StandardEvaluationContext ctx = new StandardEvaluationContext();
            ctx.setVariable("state", state);
            return Boolean.TRUE.equals(
                    spelParser.parseExpression(condition).getValue(ctx, Boolean.class));
        } catch (Exception e) {
            log.warn("SpEL condition evaluation failed for '{}': {}", condition, e.getMessage());
            return false;
        }
    }
}
