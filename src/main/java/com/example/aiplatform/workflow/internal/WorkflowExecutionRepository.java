package com.example.aiplatform.workflow.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface WorkflowExecutionRepository extends JpaRepository<WorkflowExecution, UUID> {
    List<WorkflowExecution> findAllByWorkflowIdAndTenantIdOrderByStartedAtDesc(UUID workflowId, UUID tenantId);
    Optional<WorkflowExecution> findByIdAndTenantId(UUID id, UUID tenantId);
}
