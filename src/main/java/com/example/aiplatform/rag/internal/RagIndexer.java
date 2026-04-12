package com.example.aiplatform.rag.internal;

import com.example.aiplatform.tenant.api.TenantContextApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Kafka consumer, индексирующий документы в pgvector.
 * Группа: rag-indexer (одна реплика на кластер достаточна для начала).
 */
@Component
class RagIndexer {

    private static final Logger log = LoggerFactory.getLogger(RagIndexer.class);
    private static final int CHUNK_SIZE = 512;
    private static final int CHUNK_OVERLAP = 64;

    private final KbDocumentRepository documentRepository;
    private final TenantAwareVectorStore vectorStore;
    private final TokenTextSplitter splitter;

    RagIndexer(KbDocumentRepository documentRepository,
               TenantAwareVectorStore vectorStore) {
        this.documentRepository = documentRepository;
        this.vectorStore = vectorStore;
        this.splitter = new TokenTextSplitter(CHUNK_SIZE, CHUNK_OVERLAP, 5, 10000, true);
    }

    @KafkaListener(topics = DocumentIngestionService.INGEST_TOPIC, groupId = "rag-indexer")
    public void handleIngest(RagIngestMessage message) {
        log.info("Indexing document: docId={} kbId={} tenant={}",
                message.documentId(), message.kbId(), message.tenantId());

        // Устанавливаем TenantContext для RLS
        TenantContextApi.setCurrentTenant(message.tenantId().toString());

        try {
            KbDocument doc = documentRepository.findById(message.documentId()).orElse(null);
            if (doc == null) {
                log.warn("Document not found in DB, skipping: {}", message.documentId());
                return;
            }

            // Обновляем статус → PROCESSING (короткая транзакция)
            updateStatus(doc.getId(), DocumentStatus.PROCESSING, null, null);

            // Разбиваем на чанки — вне транзакции
            var sourceDoc = new Document(message.content(), Map.of(
                    "tenant_id", message.tenantId().toString(),
                    "kb_id", message.kbId().toString(),
                    "document_id", message.documentId().toString(),
                    "document_name", message.documentName()
            ));
            List<Document> chunks = splitter.split(sourceDoc);

            // Сохраняем в pgvector — внешний вызов, без DB-транзакции
            vectorStore.addDocuments(message.tenantId(), message.kbId(), chunks);

            // Обновляем статус → INDEXED (короткая транзакция)
            updateStatus(doc.getId(), DocumentStatus.INDEXED, null, chunks.size());

            log.info("Document indexed: docId={} chunks={}", message.documentId(), chunks.size());
        } catch (Exception e) {
            log.error("Failed to index document: docId={}", message.documentId(), e);
            try {
                updateStatus(message.documentId(), DocumentStatus.FAILED, e.getMessage(), null);
            } catch (Exception ex) {
                log.error("Could not update document status to FAILED: {}", message.documentId(), ex);
            }
        } finally {
            TenantContextApi.clear();
        }
    }

    @org.springframework.transaction.annotation.Transactional
    void updateStatus(java.util.UUID docId, DocumentStatus status, String error, Integer chunks) {
        documentRepository.findById(docId).ifPresent(doc -> {
            doc.setStatus(status);
            if (error != null) doc.setErrorMessage(error);
            if (chunks != null) doc.setChunkCount(chunks);
            documentRepository.save(doc);
        });
    }
}
