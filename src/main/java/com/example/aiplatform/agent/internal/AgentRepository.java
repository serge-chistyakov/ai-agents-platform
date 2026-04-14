package com.example.aiplatform.agent.internal;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AgentRepository extends JpaRepository<Agent, UUID> {

    @EntityGraph(attributePaths = "modelProvider")
    List<Agent> findAllByTenantIdAndIsActiveTrue(UUID tenantId);

    @EntityGraph(attributePaths = "modelProvider")
    Optional<Agent> findByIdAndTenantId(UUID id, UUID tenantId);

    @EntityGraph(attributePaths = "modelProvider")
    Optional<Agent> findByNameAndTenantIdAndIsActiveTrue(String name, UUID tenantId);
}
