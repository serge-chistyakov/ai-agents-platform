package com.example.aiplatform.rag.internal;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Враппер над PgVectorStore, добавляющий фильтрацию по tenant_id и kb_id.
 * При сохранении документов автоматически обогащает метаданные.
 */
@Service
public class TenantAwareVectorStore {

    private final PgVectorStore pgVectorStore;
    private final MeterRegistry meterRegistry;

    public TenantAwareVectorStore(PgVectorStore pgVectorStore, MeterRegistry meterRegistry) {
        this.pgVectorStore = pgVectorStore;
        this.meterRegistry = meterRegistry;
    }

    /**
     * Добавляет документы в векторное хранилище, обогащая метаданными тенанта и базы знаний.
     */
    public void addDocuments(UUID tenantId, UUID kbId, List<Document> documents) {
        var enriched = documents.stream()
                .map(doc -> {
                    Map<String, Object> metadata = new HashMap<>(doc.getMetadata());
                    metadata.put("tenant_id", tenantId.toString());
                    metadata.put("kb_id", kbId.toString());
                    return new Document(doc.getText(), metadata);
                })
                .toList();
        pgVectorStore.add(enriched);
    }

    /**
     * Поиск похожих документов с фильтрацией по тенанту и базе знаний.
     */
    public List<Document> similaritySearch(UUID tenantId, UUID kbId, String query, int topK) {
        String filter = "tenant_id == '" + tenantId + "' && kb_id == '" + kbId + "'";
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .filterExpression(filter)
                .topK(topK)
                .build();
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            return pgVectorStore.similaritySearch(request);
        } finally {
            sample.stop(Timer.builder("rag.retrieval.latency")
                    .tag("kb_id", kbId.toString())
                    .register(meterRegistry));
        }
    }

    /**
     * Возвращает нижележащий PgVectorStore для прямой передачи в QuestionAnswerAdvisor.
     */
    public PgVectorStore getRawStore() {
        return pgVectorStore;
    }
}
