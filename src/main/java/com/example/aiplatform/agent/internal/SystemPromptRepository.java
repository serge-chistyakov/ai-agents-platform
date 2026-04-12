package com.example.aiplatform.agent.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SystemPromptRepository extends JpaRepository<SystemPrompt, UUID> {

    List<SystemPrompt> findAllByAgentIdAndTenantIdOrderByVersionDesc(UUID agentId, UUID tenantId);

    Optional<SystemPrompt> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<SystemPrompt> findByAgentIdAndTenantIdAndIsActiveTrue(UUID agentId, UUID tenantId);

    Optional<SystemPrompt> findTopByAgentIdAndTenantIdOrderByVersionDesc(UUID agentId, UUID tenantId);

    @Modifying
    @Query("UPDATE SystemPrompt sp SET sp.isActive = false WHERE sp.agentId = :agentId AND sp.tenantId = :tenantId")
    void deactivateAllForAgent(UUID agentId, UUID tenantId);
}
