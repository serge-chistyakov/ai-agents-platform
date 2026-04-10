package com.example.aiplatform.chat.api;

import com.example.aiplatform.chat.internal.ChatRequest;
import com.example.aiplatform.chat.internal.ChatResponse;
import com.example.aiplatform.chat.internal.ChatService;
import com.example.aiplatform.chat.internal.Conversation;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Chat", description = "Диалоговый API к LLM-агентам")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/api/v1/chat/completions")
    @Operation(summary = "Синхронный ответ агента")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return chatService.chat(request, tenantId);
    }

    @PostMapping(value = "/api/v1/chat/completions/stream",
                 produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Стриминговый ответ агента (SSE)")
    public Flux<String> stream(@Valid @RequestBody ChatRequest request) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return chatService.streamChat(request, tenantId);
    }

    @GetMapping("/api/v1/conversations")
    @Operation(summary = "Список диалогов тенанта")
    public List<ConversationResponse> listConversations() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return chatService.listConversations(tenantId).stream()
                .map(ConversationResponse::from)
                .toList();
    }

    @GetMapping("/api/v1/conversations/{id}")
    @Operation(summary = "Получить диалог по ID")
    public ConversationResponse getConversation(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ConversationResponse.from(chatService.getConversation(id, tenantId));
    }

    @DeleteMapping("/api/v1/conversations/{id}")
    @Operation(summary = "Удалить диалог и его историю")
    public void deleteConversation(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        chatService.deleteConversation(id, tenantId);
    }
}
