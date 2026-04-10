package com.example.aiplatform.agent.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ModelProviderRepository extends JpaRepository<ModelProvider, UUID> {

    List<ModelProvider> findAllByTenantIdAndIsActiveTrue(UUID tenantId);

    Optional<ModelProvider> findByIdAndTenantId(UUID id, UUID tenantId);
}
