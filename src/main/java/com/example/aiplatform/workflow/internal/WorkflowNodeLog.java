package com.example.aiplatform.workflow.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "workflow_node_logs")
public class WorkflowNodeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "execution_id", nullable = false)
    private UUID executionId;

    @Column(name = "node_id", nullable = false)
    private String nodeId;

    @Column(name = "node_type", nullable = false)
    private String nodeType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NodeLogStatus status = NodeLogStatus.RUNNING;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_state", columnDefinition = "jsonb")
    private Map<String, Object> inputState;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "output_state", columnDefinition = "jsonb")
    private Map<String, Object> outputState;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "started_at", nullable = false, updatable = false)
    private OffsetDateTime startedAt = OffsetDateTime.now();

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    protected WorkflowNodeLog() {}

    public WorkflowNodeLog(UUID executionId, String nodeId, String nodeType) {
        this.executionId = executionId;
        this.nodeId = nodeId;
        this.nodeType = nodeType;
    }

    public UUID getId() { return id; }
    public UUID getExecutionId() { return executionId; }
    public String getNodeId() { return nodeId; }
    public String getNodeType() { return nodeType; }
    public NodeLogStatus getStatus() { return status; }
    public void setStatus(NodeLogStatus status) { this.status = status; }
    public Map<String, Object> getInputState() { return inputState; }
    public void setInputState(Map<String, Object> inputState) { this.inputState = inputState; }
    public Map<String, Object> getOutputState() { return outputState; }
    public void setOutputState(Map<String, Object> outputState) { this.outputState = outputState; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public OffsetDateTime getStartedAt() { return startedAt; }
    public OffsetDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(OffsetDateTime completedAt) { this.completedAt = completedAt; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
}
