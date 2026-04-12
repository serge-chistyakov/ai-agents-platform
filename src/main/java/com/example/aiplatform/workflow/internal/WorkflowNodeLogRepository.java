package com.example.aiplatform.workflow.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface WorkflowNodeLogRepository extends JpaRepository<WorkflowNodeLog, UUID> {
    List<WorkflowNodeLog> findAllByExecutionIdOrderByStartedAt(UUID executionId);
}
