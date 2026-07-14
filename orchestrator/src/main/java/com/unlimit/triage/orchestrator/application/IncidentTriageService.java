package com.unlimit.triage.orchestrator.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import com.unlimit.triage.orchestrator.application.port.out.KnowledgeBasePort;
import com.unlimit.triage.orchestrator.application.port.out.LlmPort;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.Hypothesis;
import com.unlimit.triage.orchestrator.domain.model.IncidentContext;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import com.unlimit.triage.orchestrator.domain.service.IncidentParser;
import com.unlimit.triage.orchestrator.domain.service.PromptFactory;
import com.unlimit.triage.orchestrator.domain.service.ResponseParseException;
import com.unlimit.triage.orchestrator.domain.service.ResponseParser;
import com.unlimit.triage.orchestrator.domain.service.ResultValidator;

import java.util.List;

public class IncidentTriageService implements TriageIncidentUseCase {

    private final IncidentParser incidentParser;
    private final KnowledgeBasePort knowledgeBase;
    private final PromptFactory promptFactory;
    private final LlmPort llm;
    private final ResponseParser responseParser;
    private final ResultValidator validator;
    private final int maxRetries;

    public IncidentTriageService(IncidentParser incidentParser,
                                 KnowledgeBasePort knowledgeBase,
                                 PromptFactory promptFactory,
                                 LlmPort llm,
                                 ResponseParser responseParser,
                                 ResultValidator validator,
                                 int maxRetries) {
        this.incidentParser = incidentParser;
        this.knowledgeBase = knowledgeBase;
        this.promptFactory = promptFactory;
        this.llm = llm;
        this.responseParser = responseParser;
        this.validator = validator;
        this.maxRetries = Math.max(0, maxRetries);
    }

    @Override
    public TriageResult triage(String incidentText) {
        if (incidentText == null || incidentText.isBlank()) {
            throw new IllegalArgumentException("incident text must not be blank");
        }

        ExtractedSignals signals = incidentParser.parse(incidentText);

        KnowledgeContext knowledge = knowledgeBase.retrieve(incidentText, signals);
        IncidentContext context = new IncidentContext(incidentText, signals, knowledge);

        String system = promptFactory.systemPrompt();
        String user = promptFactory.userPrompt(context);

        List<String> lastErrors = List.of("no attempts were made");
        int totalAttempts = maxRetries + 1;

        for (int attempt = 1; attempt <= totalAttempts; attempt++) {

            String raw = llm.generate(system, user);

            try {
                JsonNode node = responseParser.parse(raw);
                List<String> errors = validator.validate(node);
                if (errors.isEmpty()) {
                    return validator.toResult(node);
                }
                lastErrors = errors;
            } catch (ResponseParseException e) {
                lastErrors = List.of("output was not valid JSON: " + e.getMessage());
            }

            if (attempt < totalAttempts) {
                user = promptFactory.refine(user, lastErrors);
            }
        }

        return degradedFallback(totalAttempts, lastErrors);
    }

    private TriageResult degradedFallback(int attempts, List<String> lastErrors) {
        String reasons = String.join("; ", lastErrors);
        return new TriageResult(
                Category.OTHER,
                "Automated triage could not produce a validated verdict after " + attempts
                        + " attempt(s); manual review is required.",
                Severity.MEDIUM,
                List.of(new Hypothesis(
                        "Model output failed validation",
                        "The language model's response did not satisfy the required schema after "
                                + attempts + " attempt(s). Last validation issues: " + reasons,
                        List.of(
                                "Re-run the triage; transient model output issues often clear on retry",
                                "Escalate to a human on-call engineer to analyze the incident manually"))));
    }
}
