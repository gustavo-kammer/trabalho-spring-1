package com.example.ricceta_mia.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class OpenAiConfig {

    @Bean
    @ConditionalOnExpression("'${app.ai.openai.api-key:}' != ''")
    public ChatModel chatModel(@Value("${app.ai.openai.api-key}") String apiKey,
                               @Value("${app.ai.openai.model}") String model,
                               @Value("${app.ai.openai.timeout}") Duration timeout,
                               @Value("${app.ai.openai.max-retries}") int maxRetries,
                               @Value("${app.ai.openai.log-requests}") boolean logRequests) {
        return OpenAiChatModel.builder()
                .apiKey(apiKey)
                .modelName(model)
                .temperature(0.2)
                .responseFormat("json_object")
                .timeout(timeout)
                .maxRetries(maxRetries)
                .logRequests(logRequests)
                .logResponses(logRequests)
                .build();
    }
}
