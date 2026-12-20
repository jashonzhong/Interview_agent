package com.interview.rag.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RAG 层配置。
 *
 * 为什么手动配置 EmbeddingModel？
 * - Chat 走 DeepSeek（spring.ai.openai.* 自动配置）
 * - Embedding 走 本地ollama OpenAI 兼容模式（手动 bean）
 * - 两个 provider 的 base-url 不同，starter 自动配置只能配一个，所以 Embedding 手动来。
 *
 * 面试讲点：LLM 与 Embedding 模型解耦，可独立切换。
 */
@Configuration
@EnableConfigurationProperties(RagProperties.class)
public class RagConfig {

    @Bean
    public EmbeddingModel embeddingModel(
            @Value("${app.embedding.api-key}") String apiKey,
            @Value("${app.embedding.base-url}") String baseUrl,
            @Value("${app.embedding.model}") String model) {

        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .build();

        return new OpenAiEmbeddingModel(api,
                org.springframework.ai.document.MetadataMode.EMBED,
                OpenAiEmbeddingOptions.builder()
                        .model(model)
                        .build());
    }
}
