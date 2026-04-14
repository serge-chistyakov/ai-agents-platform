package com.example.aiplatform.workflow.internal;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.example.aiplatform.shared.exception.ApiException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.scheduler.Schedulers;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Оркестратор выполнения воркфлоу на базе Spring AI Alibaba {@link com.alibaba.cloud.ai.graph.StateGraph}.
 *
 * <p>Жизненный цикл:
 * <ol>
 *   <li>{@link #startExecution} — создаёт запись {@link WorkflowExecution},
 *       собирает {@link CompiledGraph} через {@link WorkflowGraphBuilder},
 *       запускает потоковое выполнение на фоновом планировщике.
 *   <li>Выполнение завершается в одном из трёх статусов:
 *       {@code COMPLETED} (нормальное завершение), {@code PAUSED} (HUMAN_FEEDBACK interrupt)
 *       или {@code FAILED} (необработанная ошибка).
 *   <li>{@link #resumeExecution} — возобновляет PAUSED-выполнение: добавляет {@code humanInput}
 *       в стейт через {@code RunnableConfig.addStateUpdate} и перезапускает граф с флагом
 *       {@code resume()}.
 * </ol>
 *
 * <p>Логирование узлов реализуется через {@link NodeLoggingListener}.
 * Чекпоинты хранятся в {@link BaseCheckpointSaver} (по умолчанию — in-memory {@link com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver}).
 */
@Service
public class WorkflowEngine {

    private static final Logger log = LoggerFactory.getLogger(WorkflowEngine.class);

    private final WorkflowService workflowService;
    private final WorkflowExecutionService executionService;
    private final WorkflowGraphBuilder graphBuilder;
    private final BaseCheckpointSaver checkpointSaver;
    private final MeterRegistry meterRegistry;

    public WorkflowEngine(WorkflowService workflowService,
                          WorkflowExecutionService executionService,
                          WorkflowGraphBuilder graphBuilder,
                          BaseCheckpointSaver checkpointSaver,
                          MeterRegistry meterRegistry) {
        this.workflowService = workflowService;
        this.executionService = executionService;
        this.graphBuilder = graphBuilder;
        this.checkpointSaver = checkpointSaver;
        this.meterRegistry = meterRegistry;
    }

    // ── Public API ─────────────────────────────────────────────────────────────

    /**
     * Создаёт запись выполнения и запускает граф асинхронно.
     *
     * @return {@link WorkflowExecution} со статусом {@code RUNNING}
     */
    public WorkflowExecution startExecution(UUID workflowId,
                                             Map<String, Object> input,
                                             UUID tenantId) {
        workflowService.getWorkflow(workflowId, tenantId); // проверка прав доступа
        WorkflowExecution execution = executionService.createExecution(workflowId, tenantId, input);
        log.info("Starting execution {} for workflow {} (tenant {})",
                execution.getId(), workflowId, tenantId);

        runGraphAsync(execution, input, false, tenantId);
        return execution;
    }

    /**
     * Возобновляет PAUSED-выполнение с ответом пользователя.
     */
    public WorkflowExecution resumeExecution(UUID executionId,
                                              String humanInput,
                                              UUID tenantId) {
        WorkflowExecution execution = executionService.getExecution(executionId, tenantId);
        if (execution.getStatus() != ExecutionStatus.PAUSED) {
            throw ApiException.conflict(
                    "Execution " + executionId + " is not paused, current status: "
                            + execution.getStatus());
        }
        executionService.resumeExecution(executionId);

        Map<String, Object> stateUpdate = humanInput != null
                ? Map.of("humanInput", humanInput)
                : Map.of();

        log.info("Resuming execution {} with humanInput present={}", executionId, humanInput != null);
        runGraphAsync(execution, stateUpdate, true, tenantId);
        return executionService.getExecution(executionId, tenantId);
    }

    // ── Internal ───────────────────────────────────────────────────────────────

    private void runGraphAsync(WorkflowExecution execution,
                                Map<String, Object> input,
                                boolean resume,
                                UUID tenantId) {
        Workflow workflow;
        try {
            workflow = workflowService.getWorkflow(execution.getWorkflowId(), tenantId);
        } catch (Exception e) {
            log.error("Failed to load workflow for execution {}", execution.getId(), e);
            executionService.markFailed(execution.getId(), e.getMessage());
            return;
        }

        NodeLoggingListener listener = new NodeLoggingListener(
                execution.getId(), workflow.getDefinition(), executionService);

        CompiledGraph graph;
        try {
            graph = graphBuilder.build(workflow.getDefinition(), tenantId, listener, checkpointSaver);
        } catch (Exception e) {
            log.error("Failed to build graph for execution {}", execution.getId(), e);
            executionService.markFailed(execution.getId(), "Graph build error: " + e.getMessage());
            return;
        }

        RunnableConfig config = resume
                ? RunnableConfig.builder()
                        .threadId(execution.getId().toString())
                        .addStateUpdate(input)
                        .resume()
                        .build()
                : RunnableConfig.builder()
                        .threadId(execution.getId().toString())
                        .build();

        UUID executionId = execution.getId();
        AtomicReference<NodeOutput> lastOutput = new AtomicReference<>();
        long startNanos = System.nanoTime();

        graph.stream(resume ? Map.of() : input, config)
                .subscribeOn(Schedulers.boundedElastic())
                .doOnNext(lastOutput::set)
                .subscribe(
                        output -> log.trace("Node emitted: {} (execution {})", output.node(), executionId),
                        error -> {
                            recordExecutionDuration(startNanos, "failed");
                            log.error("Execution {} failed", executionId, error);
                            executionService.markFailed(executionId, error.getMessage());
                        },
                        () -> {
                            String status = resolveCompletionStatus(lastOutput.get());
                            recordExecutionDuration(startNanos, status);
                            handleStreamComplete(executionId, lastOutput.get());
                        }
                );
    }

    private void recordExecutionDuration(long startNanos, String status) {
        meterRegistry.timer("workflow.execution.duration", "status", status)
                .record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
    }

    private String resolveCompletionStatus(NodeOutput last) {
        if (last == null || last.isEND()) return "completed";
        return "paused";
    }

    /**
     * Вызывается когда Flux завершился (нет ошибки).
     * Если последний узел — END → выполнение завершено нормально.
     * Иначе → выполнение прервано (HUMAN_FEEDBACK).
     */
    private void handleStreamComplete(UUID executionId, NodeOutput last) {
        if (last == null) {
            // Пустой граф — нет узлов
            executionService.markCompleted(executionId, Map.of());
            log.info("Execution {} completed (empty graph)", executionId);
        } else if (last.isEND()) {
            executionService.markCompleted(executionId, last.state().data());
            log.info("Execution {} completed", executionId);
        } else {
            // Граф прерван (interruptsAfter на HUMAN_FEEDBACK)
            executionService.markPaused(executionId, last.node(), last.state().data());
            log.info("Execution {} paused at node '{}'", executionId, last.node());
        }
    }
}
