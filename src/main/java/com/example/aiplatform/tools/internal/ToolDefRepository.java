package com.example.aiplatform.tools.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ToolDefRepository extends JpaRepository<ToolDef, UUID> {
    List<ToolDef> findAllByTenantIdAndIsActiveTrue(UUID tenantId);
    Optional<ToolDef> findByIdAndTenantId(UUID id, UUID tenantId);
}
