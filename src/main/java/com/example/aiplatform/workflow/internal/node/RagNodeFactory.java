package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.rag.api.RagFacade;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Выполняет поиск по базе знаний (RAG retrieval) и помещает контекст в стейт.
 * Конфигурация: knowledgeBaseId (UUID), queryKey (default "input"),
 *               outputKey (default "context"), topK (default 5).
 */
@Component
class RagNodeFactory implements WorkflowNodeFactory {

    private final RagFacade ragFacade;

    RagNodeFactory(RagFacade ragFacade) {
        this.ragFacade = ragFacade;
    }

    @Override
    public NodeType supports() { return NodeType.RAG; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        UUID knowledgeBaseId = UUID.fromString(def.configString("knowledgeBaseId"));
        String queryKey = def.configString("queryKey", "input");
        String outputKey = def.configString("outputKey", "context");
        int topK = def.config() != null
                ? ((Number) def.config().getOrDefault("topK", 5)).intValue()
                : 5;

        return state -> {
            String query = state.data().getOrDefault(queryKey, "").toString();
            String context = ragFacade.query(knowledgeBaseId, query, tenantId, topK);
            return Map.of(outputKey, context);
        };
    }
}
