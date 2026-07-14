package com.unlimit.triage.orchestrator.application;

import com.unlimit.triage.orchestrator.application.port.out.KnowledgeBasePort;
import com.unlimit.triage.orchestrator.application.port.out.LlmPort;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import com.unlimit.triage.orchestrator.domain.service.IncidentParser;
import com.unlimit.triage.orchestrator.domain.service.PromptFactory;
import com.unlimit.triage.orchestrator.domain.service.ResponseParser;
import com.unlimit.triage.orchestrator.domain.service.ResultValidator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IncidentTriageServiceTest {

    private static final String INCIDENT = "Customers cannot pay by card; payment-service timeouts calling PayGate.";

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

    private static final String GARBAGE = "I'm sorry, I can't produce that.";

    private final KnowledgeBasePort knowledgeBase = mock(KnowledgeBasePort.class);
    private final LlmPort llm = mock(LlmPort.class);

    private IncidentTriageService service(int maxRetries) {
        when(knowledgeBase.retrieve(anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new KnowledgeContext("CATALOG", List.of()));
        return new IncidentTriageService(
                new IncidentParser(), knowledgeBase, new PromptFactory(),
                llm, new ResponseParser(), new ResultValidator(), maxRetries);
    }

    @Test
    void returnsResultOnFirstValidResponse() {
        when(llm.generate(anyString(), anyString())).thenReturn(VALID_EN);

        TriageResult result = service(2).triage(INCIDENT);

        assertThat(result.category()).isEqualTo(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
        assertThat(result.severity()).isEqualTo(Severity.HIGH);
        verify(llm, times(1)).generate(anyString(), anyString());
    }

    @Test
    void recoversAfterInvalidJsonThenWrongLanguage() {

        when(llm.generate(anyString(), anyString())).thenReturn(GARBAGE, VALID_RU, VALID_EN);

        TriageResult result = service(2).triage(INCIDENT);

        assertThat(result.category()).isEqualTo(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
        assertThat(result.summary()).contains("PayGate");
        verify(llm, times(3)).generate(anyString(), anyString());
    }

    @Test
    void returnsDegradedFallbackWhenAllAttemptsFail() {
        when(llm.generate(anyString(), anyString())).thenReturn(GARBAGE);

        TriageResult result = service(1).triage(INCIDENT);

        assertThat(result.category()).isEqualTo(Category.OTHER);
        assertThat(result.severity()).isEqualTo(Severity.MEDIUM);
        assertThat(result.hypotheses()).hasSize(1);
        assertThat(result.summary()).contains("could not produce a validated verdict");
        verify(llm, times(2)).generate(anyString(), anyString());
    }

    @Test
    void rejectsBlankIncident() {
        assertThatThrownBy(() -> service(2).triage("   "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service(2).triage(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void propagatesInfrastructureFailure() {
        when(llm.generate(anyString(), anyString()))
                .thenThrow(new LlmUnavailableException("llm-agent down"));

        assertThatThrownBy(() -> service(2).triage(INCIDENT))
                .isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("down");
    }
}
