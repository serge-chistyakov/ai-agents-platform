package com.example.aiplatform.rag.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionService.class);
    static final String INGEST_TOPIC = "rag.ingest";

    private final KbDocumentRepository documentRepository;
    private final KnowledgeBaseService kbService;
    private final KafkaTemplate<String, RagIngestMessage> kafkaTemplate;

    public DocumentIngestionService(KbDocumentRepository documentRepository,
                                    KnowledgeBaseService kbService,
                                    KafkaTemplate<String, RagIngestMessage> kafkaTemplate) {
        this.documentRepository = documentRepository;
        this.kbService = kbService;
        this.kafkaTemplate = kafkaTemplate;
    }

    public List<KbDocument> listDocuments(UUID kbId, UUID tenantId) {
        kbService.getKnowledgeBase(kbId, tenantId); // verify access
        return documentRepository.findAllByKbIdAndTenantId(kbId, tenantId);
    }

    public KbDocument getDocument(UUID docId, UUID tenantId) {
        return documentRepository.findByIdAndTenantId(docId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Document not found: " + docId));
    }

    /**
     * Создаёт запись документа и публикует задачу индексации в Kafka.
     */
    @Transactional
    public KbDocument ingestDocument(UUID tenantId, UUID kbId, String name,
                                     String content, String contentType) {
        kbService.getKnowledgeBase(kbId, tenantId); // verify access

        var doc = new KbDocument(tenantId, kbId, name, contentType, content.length());
        doc = documentRepository.save(doc);

        var message = new RagIngestMessage(tenantId, kbId, doc.getId(), name, content, contentType);
        kafkaTemplate.send(INGEST_TOPIC, doc.getId().toString(), message);

        log.info("Document queued for ingestion: docId={} kbId={} tenant={}", doc.getId(), kbId, tenantId);
        return doc;
    }

    @Transactional
    public void deleteDocument(UUID docId, UUID tenantId) {
        KbDocument doc = getDocument(docId, tenantId);
        documentRepository.delete(doc);
        // TODO: удалить чанки из vector_store по document_id в метаданных
        log.info("Document deleted: docId={} kbId={} tenant={}", docId, doc.getKbId(), tenantId);
    }
}
