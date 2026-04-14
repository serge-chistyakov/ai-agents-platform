package com.example.aiplatform.workflow.internal;

import com.alibaba.cloud.ai.graph.GraphLifecycleListener;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Реализует {@link GraphLifecycleListener} для записи логов выполнения узлов в БД.
 * Создаётся заново для каждого запуска воркфлоу.
 */
class NodeLoggingListener implements GraphLifecycleListener {

    private static final Logger log = LoggerFactory.getLogger(NodeLoggingListener.class);

    private final UUID executionId;
    private final Map<String, String> nodeTypeMap;   // nodeId → nodeType name
    private final WorkflowExecutionService executionService;

    /** nodeId → WorkflowNodeLog (in progress) */
    private final Map<String, WorkflowNodeLog> activeLogs = new ConcurrentHashMap<>();
    /** nodeId → start timestamp ms */
    private final Map<String, Long> startTimes = new ConcurrentHashMap<>();

    NodeLoggingListener(UUID executionId,
                        WorkflowDefinition def,
                        WorkflowExecutionService executionService) {
        this.executionId = executionId;
        this.executionService = executionService;
        this.nodeTypeMap = def.nodes().stream()
                .collect(Collectors.toMap(NodeDefinition::id, n -> n.type().name()));
    }

    @Override
    public void before(String nodeId, Map<String, Object> state,
                       RunnableConfig config, Long timestamp) {
        if (isSystemNode(nodeId)) return;
        String nodeType = nodeTypeMap.getOrDefault(nodeId, "UNKNOWN");
        WorkflowNodeLog nodeLog = new WorkflowNodeLog(executionId, nodeId, nodeType);
        nodeLog.setInputState(new HashMap<>(state));
        WorkflowNodeLog saved = executionService.saveNodeLog(nodeLog);
        activeLogs.put(nodeId, saved);
        startTimes.put(nodeId, timestamp != null ? timestamp : System.currentTimeMillis());
    }

    @Override
    public void after(String nodeId, Map<String, Object> state,
                      RunnableConfig config, Long timestamp) {
        if (isSystemNode(nodeId)) return;
        WorkflowNodeLog nodeLog = activeLogs.remove(nodeId);
        if (nodeLog == null) return;
        Long start = startTimes.remove(nodeId);
        long durationMs = (timestamp != null && start != null) ? timestamp - start : 0L;
        nodeLog.setStatus(NodeLogStatus.COMPLETED);
        nodeLog.setOutputState(new HashMap<>(state));
        nodeLog.setCompletedAt(OffsetDateTime.now());
        nodeLog.setDurationMs(durationMs);
        executionService.saveNodeLog(nodeLog);
        log.debug("Node {} completed in {}ms (execution {})", nodeId, durationMs, executionId);
    }

    @Override
    public void onError(String nodeId, Map<String, Object> state,
                        Throwable error, RunnableConfig config) {
        if (isSystemNode(nodeId)) return;
        WorkflowNodeLog nodeLog = activeLogs.remove(nodeId);
        startTimes.remove(nodeId);
        if (nodeLog == null) return;
        nodeLog.setStatus(NodeLogStatus.FAILED);
        nodeLog.setErrorMessage(error.getMessage());
        nodeLog.setCompletedAt(OffsetDateTime.now());
        executionService.saveNodeLog(nodeLog);
        log.warn("Node {} failed (execution {}): {}", nodeId, executionId, error.getMessage());
    }

    private static boolean isSystemNode(String nodeId) {
        return StateGraph.START.equals(nodeId) || StateGraph.END.equals(nodeId);
    }
}
