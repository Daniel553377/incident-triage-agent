package com.unlimit.triage.llmagent.bootstrap;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.unlimit.triage.llmagent.adapter.out.anthropic.AnthropicProviderAdapter;
import com.unlimit.triage.llmagent.application.GenerateTextService;
import com.unlimit.triage.llmagent.application.port.in.GenerateTextUseCase;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderPort;
import com.unlimit.triage.llmagent.config.ApiKeyResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AgentBeanConfig {

    @Bean
    public AnthropicClient anthropicClient() {
        return AnthropicOkHttpClient.builder()
                .apiKey(ApiKeyResolver.resolveFromSystem())
                .build();
    }

    @Bean
    public LlmProviderPort llmProviderPort(AnthropicClient client,
                                           @Value("${triage.model}") String model,
                                           @Value("${triage.effort}") String effort,
                                           @Value("${triage.strict-schema}") boolean strictSchema) {
        return new AnthropicProviderAdapter(client, model, effort, strictSchema);
    }

    @Bean
    public GenerateTextUseCase generateTextUseCase(LlmProviderPort provider) {
        return new GenerateTextService(provider);
    }
}
