package com.example.aiplatform.agent.internal;

import com.example.aiplatform.shared.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ModelProviderService {

    private final ModelProviderRepository repository;
    private final EncryptionService encryption;
    private final ChatModelRegistry modelRegistry;

    public ModelProviderService(ModelProviderRepository repository,
                                EncryptionService encryption,
                                ChatModelRegistry modelRegistry) {
        this.repository = repository;
        this.encryption = encryption;
        this.modelRegistry = modelRegistry;
    }

    public List<ModelProvider> listProviders(UUID tenantId) {
        return repository.findAllByTenantIdAndIsActiveTrue(tenantId);
    }

    public ModelProvider getProvider(UUID id, UUID tenantId) {
        return repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("ModelProvider not found: " + id));
    }

    @Transactional
    public ModelProvider createProvider(UUID tenantId, String name, ProviderType type,
                                        String baseUrl, String apiKey, String defaultModel) {
        ModelProvider provider = new ModelProvider(tenantId, name, type);
        provider.setBaseUrl(baseUrl);
        provider.setDefaultModel(defaultModel);
        if (apiKey != null && !apiKey.isBlank()) {
            provider.setApiKeyEncrypted(encryption.encrypt(apiKey));
        }
        return repository.save(provider);
    }

    @Transactional
    public ModelProvider updateProvider(UUID id, UUID tenantId, String name,
                                        String baseUrl, String apiKey, String defaultModel) {
        ModelProvider provider = getProvider(id, tenantId);
        if (name != null) provider.setName(name);
        if (baseUrl != null) provider.setBaseUrl(baseUrl);
        if (defaultModel != null) provider.setDefaultModel(defaultModel);
        if (apiKey != null && !apiKey.isBlank()) {
            provider.setApiKeyEncrypted(encryption.encrypt(apiKey));
            // Инвалидируем кэш ChatModel для этого провайдера
            String cacheKey = id + ":" + (defaultModel != null ? defaultModel : provider.getDefaultModel());
            modelRegistry.evict(cacheKey);
        }
        return repository.save(provider);
    }

    @Transactional
    public void deleteProvider(UUID id, UUID tenantId) {
        ModelProvider provider = getProvider(id, tenantId);
        provider.setActive(false);
        repository.save(provider);
    }

    /** Тестирует подключение к провайдеру — попытка создать модель без вызова LLM. */
    public boolean testConnection(UUID id, UUID tenantId) {
        ModelProvider provider = getProvider(id, tenantId);
        try {
            AgentModelConfig config = new AgentModelConfig(
                    provider.getId(),
                    provider.getDefaultModel() != null ? provider.getDefaultModel() : "gpt-4o",
                    null, null
            );
            modelRegistry.resolve(config);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
