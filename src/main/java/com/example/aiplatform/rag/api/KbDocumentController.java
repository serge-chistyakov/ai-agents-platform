package com.example.aiplatform.rag.api;

import com.example.aiplatform.rag.internal.DocumentIngestionService;
import com.example.aiplatform.rag.internal.TenantAwareVectorStore;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/knowledge-bases/{kbId}/documents")
@Tag(name = "KB Documents", description = "Управление документами в базах знаний")
public class KbDocumentController {

    private final DocumentIngestionService ingestionService;
    private final TenantAwareVectorStore vectorStore;

    public KbDocumentController(DocumentIngestionService ingestionService,
                                TenantAwareVectorStore vectorStore) {
        this.ingestionService = ingestionService;
        this.vectorStore = vectorStore;
    }

    @GetMapping
    @Operation(summary = "Список документов в базе знаний")
    public List<KbDocumentResponse> list(@PathVariable UUID kbId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ingestionService.listDocuments(kbId, tenantId).stream()
                .map(KbDocumentResponse::from)
                .toList();
    }

    @GetMapping("/{docId}")
    @Operation(summary = "Получить документ по ID")
    public KbDocumentResponse get(@PathVariable UUID kbId, @PathVariable UUID docId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return KbDocumentResponse.from(ingestionService.getDocument(docId, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Загрузить документ и поставить в очередь на индексацию")
    public KbDocumentResponse ingest(@PathVariable UUID kbId,
                                     @Valid @RequestBody KbDocumentRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        String contentType = req.contentType() != null ? req.contentType() : "text/plain";
        return KbDocumentResponse.from(
                ingestionService.ingestDocument(tenantId, kbId, req.name(), req.content(), contentType));
    }

    @DeleteMapping("/{docId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить документ")
    public void delete(@PathVariable UUID kbId, @PathVariable UUID docId) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        ingestionService.deleteDocument(docId, tenantId);
    }

    @PostMapping("/query")
    @Operation(summary = "Семантический поиск по базе знаний")
    public QueryResponse query(@PathVariable UUID kbId,
                               @Valid @RequestBody QueryRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        var results = vectorStore.similaritySearch(tenantId, kbId, req.query(), req.topK());
        var chunks = results.stream()
                .map(doc -> new QueryResponse.ChunkResult(doc.getText(), doc.getMetadata(), 0.0))
                .toList();
        return new QueryResponse(req.query(), chunks);
    }
}
