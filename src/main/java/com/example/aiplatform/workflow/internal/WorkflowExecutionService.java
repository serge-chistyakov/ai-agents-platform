package com.example.aiplatform.workflow.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WorkflowExecutionService {

    private final WorkflowExecutionRepository executionRepository;
    private final WorkflowNodeLogRepository nodeLogRepository;

    public WorkflowExecutionService(WorkflowExecutionRepository executionRepository,
                                    WorkflowNodeLogRepository nodeLogRepository) {
        this.executionRepository = executionRepository;
        this.nodeLogRepository = nodeLogRepository;
    }

    @Transactional
    public WorkflowExecution createExecution(UUID workflowId, UUID tenantId, Map<String, Object> input) {
        var execution = new WorkflowExecution(workflowId, tenantId, input);
        return executionRepository.save(execution);
    }

    public WorkflowExecution getExecution(UUID executionId, UUID tenantId) {
        return executionRepository.findByIdAndTenantId(executionId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Execution not found: " + executionId));
    }

    public List<WorkflowExecution> listExecutions(UUID workflowId, UUID tenantId) {
        return executionRepository.findAllByWorkflowIdAndTenantIdOrderByStartedAtDesc(workflowId, tenantId);
    }

    public List<WorkflowNodeLog> listLogs(UUID executionId) {
        return nodeLogRepository.findAllByExecutionIdOrderByStartedAt(executionId);
    }

    /** Сохраняет или обновляет запись лога узла. Выполняется в отдельной транзакции,
     *  чтобы не откатывалась вместе с основной при сбое. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public WorkflowNodeLog saveNodeLog(WorkflowNodeLog log) {
        return nodeLogRepository.save(log);
    }

    /** Обновляет статус выполнения в отдельной транзакции. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public WorkflowExecution updateExecution(WorkflowExecution execution) {
        return executionRepository.save(execution);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(UUID executionId, Map<String, Object> output) {
        executionRepository.findById(executionId).ifPresent(exec -> {
            exec.setStatus(ExecutionStatus.COMPLETED);
            exec.setOutput(output);
            exec.setCompletedAt(OffsetDateTime.now());
            executionRepository.save(exec);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID executionId, String errorMessage) {
        executionRepository.findById(executionId).ifPresent(exec -> {
            exec.setStatus(ExecutionStatus.FAILED);
            exec.setErrorMessage(errorMessage);
            exec.setCompletedAt(OffsetDateTime.now());
            executionRepository.save(exec);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPaused(UUID executionId, String pausedAtNode, Map<String, Object> stateSnapshot) {
        executionRepository.findById(executionId).ifPresent(exec -> {
            exec.setStatus(ExecutionStatus.PAUSED);
            exec.setPausedAtNode(pausedAtNode);
            exec.setStateSnapshot(stateSnapshot);
            executionRepository.save(exec);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void resumeExecution(UUID executionId) {
        executionRepository.findById(executionId).ifPresent(exec -> {
            exec.setStatus(ExecutionStatus.RUNNING);
            exec.setPausedAtNode(null);
            executionRepository.save(exec);
        });
    }
}
