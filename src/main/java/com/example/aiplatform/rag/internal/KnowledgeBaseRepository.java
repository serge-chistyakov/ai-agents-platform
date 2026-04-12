package com.example.aiplatform.rag.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBase, UUID> {
    List<KnowledgeBase> findAllByTenantIdAndIsActiveTrue(UUID tenantId);
    Optional<KnowledgeBase> findByIdAndTenantId(UUID id, UUID tenantId);
}
