package com.example.aiplatform.rag.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KbDocumentRepository extends JpaRepository<KbDocument, UUID> {
    List<KbDocument> findAllByKbIdAndTenantId(UUID kbId, UUID tenantId);
    Optional<KbDocument> findByIdAndTenantId(UUID id, UUID tenantId);
    long countByKbIdAndStatus(UUID kbId, DocumentStatus status);
}
