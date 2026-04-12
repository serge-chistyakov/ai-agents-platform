package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.KnowledgeBaseService;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/knowledge-bases")
@Tag(name = "Knowledge Bases", description = "Управление базами знаний для RAG")
public class KnowledgeBaseController {

    private final KnowledgeBaseService kbService;

    public KnowledgeBaseController(KnowledgeBaseService kbService) {
        this.kbService = kbService;
    }

    @GetMapping
    @Operation(summary = "Список баз знаний")
    public List<KnowledgeBaseResponse> list() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return kbService.listKnowledgeBases(tenantId).stream()
                .map(KnowledgeBaseResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить базу знаний по ID")
    public KnowledgeBaseResponse get(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return KnowledgeBaseResponse.from(kbService.getKnowledgeBase(id, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать базу знаний")
    public KnowledgeBaseResponse create(@Valid @RequestBody KnowledgeBaseRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return KnowledgeBaseResponse.from(
                kbService.createKnowledgeBase(tenantId, req.name(), req.description()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить базу знаний")
    public KnowledgeBaseResponse update(@PathVariable UUID id,
                                        @RequestBody KnowledgeBaseRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return KnowledgeBaseResponse.from(
                kbService.updateKnowledgeBase(id, tenantId, req.name(), req.description()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить базу знаний (soft delete)")
    public void delete(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        kbService.deleteKnowledgeBase(id, tenantId);
    }
}
