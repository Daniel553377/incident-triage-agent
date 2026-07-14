package com.unlimit.triage.orchestrator.bootstrap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.adapter.out.knowledge.JsonResourceKnowledgeBaseAdapter;
import com.unlimit.triage.orchestrator.adapter.out.llm.HttpLlmAgentAdapter;
import com.unlimit.triage.orchestrator.application.IncidentTriageService;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import com.unlimit.triage.orchestrator.application.port.out.KnowledgeBasePort;
import com.unlimit.triage.orchestrator.application.port.out.LlmPort;
import com.unlimit.triage.orchestrator.domain.service.IncidentParser;
import com.unlimit.triage.orchestrator.domain.service.PromptFactory;
import com.unlimit.triage.orchestrator.domain.service.ResponseParser;
import com.unlimit.triage.orchestrator.domain.service.ResultValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class OrchestratorBeanConfig {

    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    public HttpClient httpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Bean
    public LlmPort llmPort(HttpClient httpClient,
                           ObjectMapper mapper,
                           @Value("${triage.llm-agent-url}") String llmAgentUrl,
                           @Value("${triage.timeout-seconds}") long timeoutSeconds) {
        return new HttpLlmAgentAdapter(llmAgentUrl, httpClient, mapper, Duration.ofSeconds(timeoutSeconds));
    }

    @Bean
    public KnowledgeBasePort knowledgeBasePort(ObjectMapper mapper) {
        return JsonResourceKnowledgeBaseAdapter.fromClasspath(mapper);
    }

    @Bean
    public IncidentParser incidentParser() {
        return new IncidentParser();
    }

    @Bean
    public PromptFactory promptFactory() {
        return new PromptFactory();
    }

    @Bean
    public ResponseParser responseParser() {
        return new ResponseParser();
    }

    @Bean
    public ResultValidator resultValidator() {
        return new ResultValidator();
    }

    @Bean
    public TriageIncidentUseCase triageIncidentUseCase(IncidentParser incidentParser,
                                                       KnowledgeBasePort knowledgeBase,
                                                       PromptFactory promptFactory,
                                                       LlmPort llm,
                                                       ResponseParser responseParser,
                                                       ResultValidator validator,
                                                       @Value("${triage.max-retries}") int maxRetries) {
        return new IncidentTriageService(
                incidentParser, knowledgeBase, promptFactory, llm, responseParser, validator, maxRetries);
    }
}
