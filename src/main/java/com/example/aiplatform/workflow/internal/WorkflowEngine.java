package com.example.aiplatform.workflow.internal;

import com.example.aiplatform.shared.exception.ApiException;
import com.example.aiplatform.tenant.api.TenantContextApi;
import com.example.aiplatform.workflow.internal.definition.EdgeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;
import com.example.aiplatform.workflow.internal.node.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Движок выполнения воркфлоу.
 * Итеративно обходит граф, выполняет NodeAction для каждого узла,
 * сохраняет логи и обновляет статус WorkflowExecution.
 */
@Service
public class WorkflowEngine {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEngine.class);
    static final String END = "__END__";

    private final WorkflowService workflowService;
    private final WorkflowExecutionService executionService;
    private final Map<com.example.aiplatform.workflow.internal.definition.NodeType, WorkflowNodeFactory> factories;
    private final ExpressionParser spelParser = new SpelExpressionParser();

    public WorkflowEngine(WorkflowService workflowService,
                          WorkflowExecutionService executionService,
                          List<WorkflowNodeFactory> factoryList) {
        this.workflowService = workflowService;
        this.executionService = executionService;
        this.factories = factoryList.stream()
                .collect(Collectors.toMap(WorkflowNodeFactory::supports, f -> f));
    }

    /**
     * Создаёт запись WorkflowExecution и запускает асинхронное выполнение.
     *
     * @return созданный WorkflowExecution (статус RUNNING)
     */
    public WorkflowExecution startExecution(UUID workflowId, Map<String, Object> input, UUID tenantId) {
        workflowService.getWorkflow(workflowId, tenantId); // проверка доступа
        WorkflowExecution execution = executionService.createExecution(workflowId, tenantId, input);
        log.info("Starting workflow execution {} for workflow {} tenant {}", execution.getId(), workflowId, tenantId);
        runAsync(execution.getId(), workflowId, new HashMap<>(input), tenantId);
        return execution;
    }

    /**
     * Возобновляет PAUSED-выполнение, добавляя humanInput в стейт.
     */
    public WorkflowExecution resumeExecution(UUID executionId, String humanInput, UUID tenantId) {
        WorkflowExecution execution = executionService.getExecution(executionId, tenantId);
        if (execution.getStatus() != ExecutionStatus.PAUSED) {
            throw ApiException.conflict(
                    "Execution " + executionId + " is not paused, current status: " + execution.getStatus());
        }

        Map<String, Object> state = execution.getStateSnapshot() != null
                ? new HashMap<>(execution.getStateSnapshot())
                : new HashMap<>();
        if (humanInput != null) {
            state.put("humanInput", humanInput);
        }

        String pausedAtNode = execution.getPausedAtNode();
        executionService.resumeExecution(executionId);

        log.info("Resuming execution {} from node {}", executionId, pausedAtNode);
        runAsyncFromNode(executionId, execution.getWorkflowId(), state, tenantId, pausedAtNode, true);
        return executionService.getExecution(executionId, tenantId);
    }

    @Async("workflowExecutor")
    protected CompletableFuture<Void> runAsync(UUID executionId, UUID workflowId,
                                                Map<String, Object> state, UUID tenantId) {
        TenantContextApi.setCurrentTenant(tenantId.toString());
        try {
            Workflow workflow = workflowService.getWorkflow(workflowId, tenantId);
            executeGraph(executionId, workflow.getDefinition(), state, tenantId,
                    workflow.getDefinition().startNodeId(), false);
        } catch (Exception e) {
            log.error("Unexpected error in workflow execution {}", executionId, e);
            executionService.markFailed(executionId, "Unexpected error: " + e.getMessage());
        } finally {
            TenantContextApi.clear();
        }
        return CompletableFuture.completedFuture(null);
    }

    @Async("workflowExecutor")
    protected CompletableFuture<Void> runAsyncFromNode(UUID executionId, UUID workflowId,
                                                        Map<String, Object> state, UUID tenantId,
                                                        String pausedNode, boolean skipPausedNode) {
        TenantContextApi.setCurrentTenant(tenantId.toString());
        try {
            Workflow workflow = workflowService.getWorkflow(workflowId, tenantId);
            WorkflowDefinition def = workflow.getDefinition();

            // Если skipPausedNode=true — начинаем с узла ПОСЛЕ паузы
            String startNode = skipPausedNode ? resolveNextNode(pausedNode, state, def) : pausedNode;
            executeGraph(executionId, def, state, tenantId, startNode, false);
        } catch (Exception e) {
            log.error("Unexpected error resuming workflow execution {}", executionId, e);
            executionService.markFailed(executionId, "Unexpected error: " + e.getMessage());
        } finally {
            TenantContextApi.clear();
        }
        return CompletableFuture.completedFuture(null);
    }

    private void executeGraph(UUID executionId, WorkflowDefinition def,
                               Map<String, Object> state, UUID tenantId,
                               String startNode, boolean skipFirst) {
        String currentNodeId = startNode;

        while (currentNodeId != null && !END.equals(currentNodeId)) {
            NodeDefinition nodeDef = def.findNode(currentNodeId);
            if (nodeDef == null) {
                executionService.markFailed(executionId, "Node not found: " + currentNodeId);
                return;
            }

            WorkflowNodeLog nodeLog = new WorkflowNodeLog(executionId, currentNodeId, nodeDef.type().name());
            nodeLog.setInputState(Collections.unmodifiableMap(new HashMap<>(state)));
            nodeLog = executionService.saveNodeLog(nodeLog);

            long startMs = System.currentTimeMillis();

            try {
                WorkflowNodeFactory factory = factories.get(nodeDef.type());
                if (factory == null) {
                    throw new IllegalStateException("No factory for node type: " + nodeDef.type());
                }

                WorkflowNodeAction action = factory.create(nodeDef, tenantId);
                NodeExecutionContext ctx = new NodeExecutionContext(executionId, currentNodeId, tenantId);
                Map<String, Object> delta = action.execute(state, ctx);

                if (delta != null) {
                    state.putAll(delta);
                }

                long durationMs = System.currentTimeMillis() - startMs;
                nodeLog.setStatus(NodeLogStatus.COMPLETED);
                nodeLog.setOutputState(Collections.unmodifiableMap(new HashMap<>(state)));
                nodeLog.setCompletedAt(OffsetDateTime.now());
                nodeLog.setDurationMs(durationMs);
                executionService.saveNodeLog(nodeLog);

                log.debug("Node {} [{}] completed in {}ms", currentNodeId, nodeDef.type(), durationMs);

            } catch (HumanFeedbackException hfe) {
                long durationMs = System.currentTimeMillis() - startMs;
                nodeLog.setStatus(NodeLogStatus.COMPLETED);
                nodeLog.setOutputState(Map.of("paused", true));
                nodeLog.setCompletedAt(OffsetDateTime.now());
                nodeLog.setDurationMs(durationMs);
                executionService.saveNodeLog(nodeLog);

                executionService.markPaused(executionId, currentNodeId, state);
                log.info("Workflow execution {} paused at node {}", executionId, currentNodeId);
                return;

            } catch (Exception e) {
                long durationMs = System.currentTimeMillis() - startMs;
                nodeLog.setStatus(NodeLogStatus.FAILED);
                nodeLog.setErrorMessage(e.getMessage());
                nodeLog.setCompletedAt(OffsetDateTime.now());
                nodeLog.setDurationMs(durationMs);
                executionService.saveNodeLog(nodeLog);

                executionService.markFailed(executionId,
                        "Node [" + currentNodeId + "] failed: " + e.getMessage());
                log.error("Workflow execution {} failed at node {}", executionId, currentNodeId, e);
                return;
            }

            currentNodeId = resolveNextNode(currentNodeId, state, def);
        }

        executionService.markCompleted(executionId, Collections.unmodifiableMap(state));
        log.info("Workflow execution {} completed", executionId);
    }

    /**
     * Определяет следующий узел по рёбрам.
     * Приоритет: conditional (первое совпавшее) → unconditional → __END__.
     */
    private String resolveNextNode(String fromNodeId, Map<String, Object> state, WorkflowDefinition def) {
        List<EdgeDefinition> edges = def.edgesFrom(fromNodeId);
        if (edges.isEmpty()) return END;

        // Сначала conditional
        for (EdgeDefinition edge : edges) {
            if (edge.isConditional() && evaluateCondition(edge.condition(), state)) {
                return edge.to();
            }
        }

        // Потом безусловные
        for (EdgeDefinition edge : edges) {
            if (!edge.isConditional()) {
                return edge.to();
            }
        }

        return END;
    }

    private boolean evaluateCondition(String condition, Map<String, Object> state) {
        try {
            StandardEvaluationContext ctx = new StandardEvaluationContext();
            ctx.setVariable("state", state);
            Boolean result = spelParser.parseExpression(condition).getValue(ctx, Boolean.class);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            log.warn("Failed to evaluate edge condition '{}': {}", condition, e.getMessage());
            return false;
        }
    }
}
