package com.example.aiplatform.agent.api;

import com.example.aiplatform.agent.internal.ModelProviderService;
import com.example.aiplatform.tenant.api.TenantContextApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/model-providers")
@Tag(name = "Model Providers", description = "Управление LLM-провайдерами")
public class ModelProviderController {

    private final ModelProviderService service;

    public ModelProviderController(ModelProviderService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Список провайдеров тенанта")
    public List<ModelProviderResponse> list() {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return service.listProviders(tenantId).stream()
                .map(ModelProviderResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить провайдера по ID")
    public ModelProviderResponse get(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ModelProviderResponse.from(service.getProvider(id, tenantId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать провайдера")
    public ModelProviderResponse create(@Valid @RequestBody ModelProviderRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ModelProviderResponse.from(
                service.createProvider(tenantId, req.name(), req.type(),
                        req.baseUrl(), req.apiKey(), req.defaultModel())
        );
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить провайдера")
    public ModelProviderResponse update(@PathVariable UUID id,
                                        @RequestBody ModelProviderRequest req) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        return ModelProviderResponse.from(
                service.updateProvider(id, tenantId, req.name(),
                        req.baseUrl(), req.apiKey(), req.defaultModel())
        );
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить провайдера (soft delete)")
    public void delete(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        service.deleteProvider(id, tenantId);
    }

    @PostMapping("/{id}/test")
    @Operation(summary = "Проверить подключение к провайдеру")
    public Map<String, Object> test(@PathVariable UUID id) {
        UUID tenantId = UUID.fromString(TenantContextApi.getCurrentTenant());
        boolean ok = service.testConnection(id, tenantId);
        return Map.of("success", ok);
    }
}
