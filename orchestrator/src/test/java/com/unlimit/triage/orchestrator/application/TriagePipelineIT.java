package com.unlimit.triage.orchestrator.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.unlimit.triage.orchestrator.adapter.out.llm.HttpLlmAgentAdapter;
import com.unlimit.triage.orchestrator.application.port.out.KnowledgeBasePort;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import com.unlimit.triage.orchestrator.domain.service.IncidentParser;
import com.unlimit.triage.orchestrator.domain.service.PromptFactory;
import com.unlimit.triage.orchestrator.domain.service.ResponseParser;
import com.unlimit.triage.orchestrator.domain.service.ResultValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TriagePipelineIT {

    private static final String INCIDENT =
            "Customers cannot pay by card; payment-service timeouts calling PayGate at 12:05 UTC.";

    private static final String VALID_EN = """
            {"category":"External payment provider issue",
             "summary":"PayGate is timing out, causing mass card-payment failures; high impact.",
             "severity":"high",
             "hypotheses":[{"title":"PayGate outage",
                            "reasoning":"Timeouts occur only when calling PayGate.",
                            "next_steps":["Check the PayGate status page","Compare error rates across providers"]}]}
            """;

    private static final String VALID_RU = """
            {"category":"External payment provider issue",
             "summary":"Внешний провайдер PayGate не отвечает вовремя, массовые сбои оплаты картой.",
             "severity":"high",
             "hypotheses":[{"title":"Сбой на стороне PayGate",
                            "reasoning":"Тайм-ауты наблюдаются только при вызове PayGate.",
                            "next_steps":["Проверить статус PayGate","Сравнить метрики ошибок"]}]}
            """;

    private final ObjectMapper mapper = new ObjectMapper();
    private final KnowledgeBasePort knowledgeBase = (text, signals) -> new KnowledgeContext("CATALOG", List.of());
    private WireMockServer server;

    @BeforeEach
    void startServer() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    private String reply(String modelOutput) {
        try {
            return mapper.writeValueAsString(Map.of("text", modelOutput));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private IncidentTriageService service(int maxRetries) {
        HttpLlmAgentAdapter llm = new HttpLlmAgentAdapter(
                server.baseUrl(), HttpClient.newHttpClient(), mapper, Duration.ofSeconds(5));
        return new IncidentTriageService(
                new IncidentParser(), knowledgeBase, new PromptFactory(),
                llm, new ResponseParser(), new ResultValidator(), maxRetries);
    }

    @Test
    void recoversFromInvalidJsonThenSucceeds() {
        server.stubFor(post(urlEqualTo("/generate")).inScenario("recover")
                .whenScenarioStateIs(STARTED)
                .willReturn(okJson(reply("sorry, no JSON this time")))
                .willSetStateTo("second"));
        server.stubFor(post(urlEqualTo("/generate")).inScenario("recover")
                .whenScenarioStateIs("second")
                .willReturn(okJson(reply(VALID_EN))));

        TriageResult result = service(2).triage(INCIDENT);

        assertThat(result.category()).isEqualTo(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
        server.verify(2, postRequestedFor(urlEqualTo("/generate")));
    }

    @Test
    void recoversFromWrongLanguageThenSucceeds() {
        server.stubFor(post(urlEqualTo("/generate")).inScenario("lang")
                .whenScenarioStateIs(STARTED)
                .willReturn(okJson(reply(VALID_RU)))
                .willSetStateTo("second"));
        server.stubFor(post(urlEqualTo("/generate")).inScenario("lang")
                .whenScenarioStateIs("second")
                .willReturn(okJson(reply(VALID_EN))));

        TriageResult result = service(2).triage(INCIDENT);

        assertThat(result.summary()).contains("PayGate");
        assertThat(result.category()).isEqualTo(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
    }

    @Test
    void fallsBackWhenAllAttemptsInvalid() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(okJson(reply("still not JSON"))));

        TriageResult result = service(1).triage(INCIDENT);

        assertThat(result.category()).isEqualTo(Category.OTHER);
        assertThat(result.summary()).contains("could not produce a validated verdict");
    }

    @Test
    void propagatesHttp500() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(serverError()));

        assertThatThrownBy(() -> service(2).triage(INCIDENT))
                .isInstanceOf(LlmUnavailableException.class);
    }
}
