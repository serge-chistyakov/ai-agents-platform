package com.example.aiplatform.agent.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.api.AnthropicApi;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Создаёт и кэширует {@link ChatModel} по конфигурации провайдера и агента.
 * TTL кэша — 2 минуты (задаётся в {@code CacheConfig}).
 * Инвалидация — через {@link #evict(String)}, вызываемый из {@link CacheInvalidationListener}.
 */
@Service
public class ChatModelRegistry {

    private static final Logger log = LoggerFactory.getLogger(ChatModelRegistry.class);

    private final ModelProviderRepository providerRepository;
    private final EncryptionService encryption;
    private final RestClient.Builder restClientBuilder;

    public ChatModelRegistry(ModelProviderRepository providerRepository,
                             EncryptionService encryption,
                             RestClient.Builder restClientBuilder) {
        this.providerRepository = providerRepository;
        this.encryption = encryption;
        this.restClientBuilder = restClientBuilder;
    }

    @Cacheable(value = "chatModels", key = "#config.cacheKey()")
    public ChatModel resolve(AgentModelConfig config) {
        ModelProvider provider = providerRepository.findById(config.modelProviderId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "ModelProvider not found: " + config.modelProviderId()));

        log.debug("Building ChatModel: provider={}, model={}", provider.getType(), config.modelName());

        String apiKey = provider.getApiKeyEncrypted() != null
                ? encryption.decrypt(provider.getApiKeyEncrypted())
                : "";

        return switch (provider.getType()) {
            case OPENAI -> buildOpenAi(apiKey, provider.getBaseUrl(), config);
            case ANTHROPIC -> buildAnthropic(apiKey, config);
            case DASHSCOPE -> buildDashScope(apiKey, config);
            case OLLAMA -> buildOllama(provider.getBaseUrl(), config);
        };
    }

    @CacheEvict(value = "chatModels", key = "#cacheKey")
    public void evict(String cacheKey) {
        log.debug("Evicting chatModels cache for key: {}", cacheKey);
    }

    private ChatModel buildOpenAi(String apiKey, String baseUrl, AgentModelConfig config) {
        OpenAiApi.Builder apiBuilder = OpenAiApi.builder()
                .apiKey(apiKey)
                .restClientBuilder(restClientBuilder.clone());
        if (baseUrl != null && !baseUrl.isBlank()) {
            apiBuilder.baseUrl(baseUrl);
        }
        OpenAiApi api = apiBuilder.build();

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.modelName())
                .temperature(config.temperature())
                .maxTokens(config.maxTokens())
                .build();

        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(options)
                .build();
    }

    private ChatModel buildAnthropic(String apiKey, AgentModelConfig config) {
        AnthropicApi api = AnthropicApi.builder().apiKey(apiKey).build();
        return AnthropicChatModel.builder()
                .anthropicApi(api)
                .build();
    }

    private ChatModel buildDashScope(String apiKey, AgentModelConfig config) {
        // DashScope провайдер через OpenAI-совместимый API
        OpenAiApi api = OpenAiApi.builder()
                .apiKey(apiKey)
                .baseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
                .build();

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(config.modelName())
                .temperature(config.temperature())
                .build();

        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(options)
                .build();
    }

    private ChatModel buildOllama(String baseUrl, AgentModelConfig config) {
        String url = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl : "http://localhost:11434";
        OllamaApi api = OllamaApi.builder().baseUrl(url).build();
        OllamaChatOptions options = OllamaChatOptions.builder()
                .model(config.modelName())
                .build();
        return OllamaChatModel.builder()
                .ollamaApi(api)
                .defaultOptions(options)
                .build();
    }
}
