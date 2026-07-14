package com.unlimit.triage.orchestrator.adapter.out.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.adapter.out.knowledge.JsonResourceKnowledgeBaseAdapter.PastIncident;
import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JsonResourceKnowledgeBaseAdapterTest {

    private static final ExtractedSignals NO_SIGNALS =
            new ExtractedSignals(List.of(), List.of(), List.of(), List.of());

    @Test
    void ranksMostRelevantIncidentFirstAndDropsIrrelevant() {
        JsonResourceKnowledgeBaseAdapter kb = new JsonResourceKnowledgeBaseAdapter("CATALOG", List.of(
                new PastIncident("INC-A", "payment timeouts calling paygate provider"),
                new PastIncident("INC-B", "reporting queries high cpu database"),
                new PastIncident("INC-C", "smtp email notification errors")));

        KnowledgeContext context = kb.retrieve(
                "card payments failing, PayGate provider timeouts",
                new ExtractedSignals(List.of("payment-service"), List.of("timeout"), List.of("PayGate"), List.of()));

        assertThat(context.serviceCatalog()).isEqualTo("CATALOG");
        assertThat(context.relevantPastIncidents()).isNotEmpty();
        assertThat(context.relevantPastIncidents().get(0)).contains("INC-A");
        assertThat(context.relevantPastIncidents()).noneMatch(s -> s.contains("INC-B"));
    }

    @Test
    void limitsToTopK() {
        JsonResourceKnowledgeBaseAdapter kb = new JsonResourceKnowledgeBaseAdapter("CATALOG", List.of(
                new PastIncident("INC-1", "database reporting queries slow"),
                new PastIncident("INC-2", "database reporting cpu high"),
                new PastIncident("INC-3", "database reporting long queries")));

        KnowledgeContext context = kb.retrieve("database reporting queries", NO_SIGNALS);

        assertThat(context.relevantPastIncidents()).hasSizeLessThanOrEqualTo(2);
    }

    @Test
    void returnsEmptyWhenNothingOverlaps() {
        JsonResourceKnowledgeBaseAdapter kb = new JsonResourceKnowledgeBaseAdapter("CATALOG", List.of(
                new PastIncident("INC-A", "payment timeouts paygate")));

        KnowledgeContext context = kb.retrieve("xylophone qwerty zzzhello", NO_SIGNALS);

        assertThat(context.relevantPastIncidents()).isEmpty();
    }

    @Test
    void loadsRealKnowledgeFromClasspath() {
        JsonResourceKnowledgeBaseAdapter kb =
                JsonResourceKnowledgeBaseAdapter.fromClasspath(new ObjectMapper());

        KnowledgeContext context = kb.retrieve(
                "cannot pay by card, payment-service timeouts calling PayGate",
                new ExtractedSignals(List.of("payment-service"), List.of("timeout"), List.of("PayGate"), List.of()));

        assertThat(context.serviceCatalog()).contains("api-gateway", "payment-service");
        assertThat(context.relevantPastIncidents()).isNotEmpty();
        assertThat(context.relevantPastIncidents().get(0)).contains("INC-101");
    }
}
