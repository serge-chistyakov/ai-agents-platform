package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.TenantAwareVectorStore;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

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
     * Поиск релевантных документов по базе знаний. Используется в workflow-узле RAG.
     *
     * @return конкатенированный текст найденных документов
     */
    public String query(UUID knowledgeBaseId, String query, UUID tenantId, int topK) {
        List<Document> docs = vectorStore.similaritySearch(tenantId, knowledgeBaseId, query, topK);
        return docs.stream()
                .map(Document::getText)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n\n"));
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
