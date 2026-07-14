package com.unlimit.triage.orchestrator.domain.service;

import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.IncidentContext;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PromptFactoryTest {

    private final PromptFactory factory = new PromptFactory();

    @Test
    void systemPromptStatesContractAndTaxonomy() {
        String system = factory.systemPrompt();
        assertThat(system)
                .contains("SINGLE JSON object")
                .contains("External payment provider issue")
                .contains("severity")
                .contains("next_steps")
                .contains("English");
    }

    @Test
    void userPromptEmbedsCatalogSignalsAndIncident() {
        IncidentContext context = new IncidentContext(
                "payments failing via PayGate",
                new ExtractedSignals(List.of("payment-service"), List.of("timeout"), List.of("PayGate"), List.of()),
                new KnowledgeContext("SERVICE-CATALOG-TEXT", List.of("[INC-101] card payments timing out")));

        String user = factory.userPrompt(context);

        assertThat(user)
                .contains("SERVICE-CATALOG-TEXT")
                .contains("[INC-101] card payments timing out")
                .contains("payment-service")
                .contains("PayGate")
                .contains("timeout")
                .contains("payments failing via PayGate")
                .contains("none detected");
    }

    @Test
    void userPromptShowsNoneWhenNoPastIncidents() {
        IncidentContext context = new IncidentContext(
                "some incident",
                new ExtractedSignals(List.of(), List.of(), List.of(), List.of()),
                new KnowledgeContext("CATALOG", List.of()));
        assertThat(factory.userPrompt(context)).contains("none");
    }

    @Test
    void refineAppendsErrorsAndInstruction() {
        String refined = factory.refine("BASE-PROMPT", List.of("bad severity", "missing summary"));
        assertThat(refined)
                .contains("BASE-PROMPT")
                .contains("REJECTED")
                .contains("bad severity")
                .contains("missing summary")
                .contains("corrected single JSON object");
    }
}
