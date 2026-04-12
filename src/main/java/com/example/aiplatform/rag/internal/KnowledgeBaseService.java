package com.example.aiplatform.rag.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class KnowledgeBaseService {

    private final KnowledgeBaseRepository kbRepository;

    public KnowledgeBaseService(KnowledgeBaseRepository kbRepository) {
        this.kbRepository = kbRepository;
    }

    public List<KnowledgeBase> listKnowledgeBases(UUID tenantId) {
        return kbRepository.findAllByTenantIdAndIsActiveTrue(tenantId);
    }

    public KnowledgeBase getKnowledgeBase(UUID kbId, UUID tenantId) {
        return kbRepository.findByIdAndTenantId(kbId, tenantId)
                .filter(KnowledgeBase::isActive)
                .orElseThrow(() -> ApiException.notFound("Knowledge base not found: " + kbId));
    }

    @Transactional
    public KnowledgeBase createKnowledgeBase(UUID tenantId, String name, String description) {
        var kb = new KnowledgeBase(tenantId, name, description);
        return kbRepository.save(kb);
    }

    @Transactional
    public KnowledgeBase updateKnowledgeBase(UUID kbId, UUID tenantId, String name, String description) {
        KnowledgeBase kb = getKnowledgeBase(kbId, tenantId);
        if (name != null) kb.setName(name);
        if (description != null) kb.setDescription(description);
        return kbRepository.save(kb);
    }

    @Transactional
    public void deleteKnowledgeBase(UUID kbId, UUID tenantId) {
        KnowledgeBase kb = getKnowledgeBase(kbId, tenantId);
        kb.setActive(false);
        kbRepository.save(kb);
    }
}
