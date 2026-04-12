package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.TenantAwareVectorStore;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Публичный фасад модуля RAG.
 * Единственная точка входа для модуля {@code chat} в модуль {@code rag}.
 */
@Service
public class RagFacade {

    private final TenantAwareVectorStore vectorStore;

    public RagFacade(TenantAwareVectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Создаёт RAG-адвизор для ChatClient с фильтрацией по тенанту и базе знаний.
     * Используется в ChatService, когда у агента включён rag_enabled=true.
     */
    public Advisor buildRagAdvisor(UUID knowledgeBaseId, UUID tenantId) {
        String filter = "tenant_id == '" + tenantId + "' && kb_id == '" + knowledgeBaseId + "'";
        SearchRequest searchRequest = SearchRequest.builder()
                .filterExpression(filter)
                .topK(5)
                .build();
        return QuestionAnswerAdvisor.builder(vectorStore.getRawStore())
                .searchRequest(searchRequest)
                .build();
    }
}
