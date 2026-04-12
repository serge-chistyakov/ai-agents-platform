package com.example.aiplatform.chat.internal;

import com.example.aiplatform.agent.api.AgentFacade;
import com.example.aiplatform.agent.api.AgentView;
import com.example.aiplatform.rag.api.RagFacade;
import com.example.aiplatform.shared.exception.ApiException;
import com.example.aiplatform.tools.api.ToolFacade;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ChatService {

    private final AgentFacade agentFacade;
    private final RagFacade ragFacade;
    private final ToolFacade toolFacade;
    private final ChatMemory chatMemory;
    private final ConversationRepository conversationRepository;

    public ChatService(AgentFacade agentFacade,
                       RagFacade ragFacade,
                       ToolFacade toolFacade,
                       ChatMemory chatMemory,
                       ConversationRepository conversationRepository) {
        this.agentFacade = agentFacade;
        this.ragFacade = ragFacade;
        this.toolFacade = toolFacade;
        this.chatMemory = chatMemory;
        this.conversationRepository = conversationRepository;
    }

    /** Синхронный ответ LLM. */
    @Transactional
    public ChatResponse chat(ChatRequest request, UUID tenantId) {
        ConversationContext ctx = resolveConversation(request, tenantId);
        ChatClient client = buildClient(ctx.agentView(), ctx.conversation().getId().toString(), tenantId);

        String content = client.prompt()
                .user(request.message())
                .call()
                .content();

        return new ChatResponse(
                ctx.conversation().getId(),
                UUID.randomUUID(),
                content,
                ctx.agentView().modelName()
        );
    }

    /** Стриминговый ответ через SSE. */
    @Transactional
    public Flux<String> streamChat(ChatRequest request, UUID tenantId) {
        ConversationContext ctx = resolveConversation(request, tenantId);
        ChatClient client = buildClient(ctx.agentView(), ctx.conversation().getId().toString(), tenantId);

        return client.prompt()
                .user(request.message())
                .stream()
                .content();
    }

    public List<Conversation> listConversations(UUID tenantId) {
        return conversationRepository.findAllByTenantIdOrderByUpdatedAtDesc(tenantId);
    }

    public Conversation getConversation(UUID conversationId, UUID tenantId) {
        return conversationRepository.findByIdAndTenantId(conversationId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Conversation not found: " + conversationId));
    }

    @Transactional
    public void deleteConversation(UUID conversationId, UUID tenantId) {
        Conversation conv = getConversation(conversationId, tenantId);
        chatMemory.clear(conversationId.toString());
        conversationRepository.delete(conv);
    }

    private ConversationContext resolveConversation(ChatRequest request, UUID tenantId) {
        AgentView agentView = agentFacade.getAgentView(request.agentId(), tenantId);

        Conversation conversation;
        if (request.conversationId() != null) {
            conversation = conversationRepository.findByIdAndTenantId(request.conversationId(), tenantId)
                    .orElseThrow(() -> ApiException.notFound(
                            "Conversation not found: " + request.conversationId()));
        } else {
            String title = request.message().length() > 100
                    ? request.message().substring(0, 100) + "..."
                    : request.message();
            conversation = conversationRepository.save(
                    new Conversation(tenantId, agentView.id(), null, title));
        }

        return new ConversationContext(agentView, conversation);
    }

    private ChatClient buildClient(AgentView agentView, String conversationId, UUID tenantId) {
        List<Advisor> advisors = new ArrayList<>();
        advisors.add(MessageChatMemoryAdvisor.builder(chatMemory)
                .conversationId(conversationId)
                .build());

        // RAG: добавляем QuestionAnswerAdvisor если у агента включён RAG
        if (agentView.ragEnabled() && agentView.knowledgeBaseId() != null) {
            advisors.add(ragFacade.buildRagAdvisor(agentView.knowledgeBaseId(), tenantId));
        }

        ChatClient.Builder builder = ChatClient.builder(agentView.chatModel())
                .defaultAdvisors(advisors.toArray(new Advisor[0]));

        // Tools: добавляем инструменты агента
        List<ToolCallback> tools = toolFacade.getToolsForAgent(agentView.id(), tenantId);
        if (!tools.isEmpty()) {
            builder.defaultToolCallbacks(tools.toArray(new ToolCallback[0]));
        }

        // TODO Phase 4: загрузить системный промпт из SystemPromptService
        // if (agentView.systemPromptId() != null) { ... }

        return builder.build();
    }

    private record ConversationContext(AgentView agentView, Conversation conversation) {}
}
