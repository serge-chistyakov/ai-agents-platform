package com.example.aiplatform.chat.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    List<Conversation> findAllByTenantIdOrderByUpdatedAtDesc(UUID tenantId);

    List<Conversation> findAllByTenantIdAndAgentIdOrderByUpdatedAtDesc(UUID tenantId, UUID agentId);

    Optional<Conversation> findByIdAndTenantId(UUID id, UUID tenantId);
}
