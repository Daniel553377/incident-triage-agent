package com.unlimit.triage.orchestrator.domain.service;

import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.IncidentContext;

import java.util.List;

public class PromptFactory {

    public String systemPrompt() {
        String labels = String.join("\", \"", Category.allLabels());
        return """
                You are an incident-triage assistant for an on-call engineer on a payment platform.
                Given a production-incident description, classify it and propose diagnostics.

                Respond with a SINGLE JSON object and NOTHING else — no prose, no markdown fences.
                Write everything in English.

                The JSON MUST match this schema exactly:
                {
                  "category": one of ["%s"],
                  "summary": string, 1-3 sentences covering what is happening, who is likely
                             affected, and how critical it is,
                  "severity": one of "low" | "medium" | "high",
                  "hypotheses": array of 1 to 3 objects, each:
                     {
                       "title": string,
                       "reasoning": string,
                       "next_steps": array of 2 to 3 concrete diagnostic steps (strings)
                     }
                }

                Severity scale:
                - high:   customer-facing failure of a core flow (payments, auth) or widespread impact.
                - medium: degraded experience or a non-core flow affected (e.g. delayed notifications).
                - low:    minor or isolated issue with little customer impact.

                Pick the single best-fitting category. Use "Other" only if none clearly applies.
                Ground your reasoning in the provided service catalog and past incidents.
                """.formatted(labels);
    }

    public String userPrompt(IncidentContext context) {
        ExtractedSignals s = context.signals();
        KnowledgeContextView knowledge = new KnowledgeContextView(context);
        return """
                SERVICE CATALOG:
                %s

                RELEVANT PAST INCIDENTS (reference only, not ground truth):
                %s

                SIGNALS EXTRACTED FROM THE NEW INCIDENT:
                - services: %s
                - error codes / timeouts: %s
                - external providers: %s
                - timestamps: %s

                INCIDENT TO TRIAGE:
                %s

                Respond with the JSON object now.
                """.formatted(
                context.knowledge().serviceCatalog(),
                knowledge.pastIncidentsOrNone(),
                orNone(s.services()),
                orNone(s.errorCodes()),
                orNone(s.providers()),
                orNone(s.timestamps()),
                context.incidentText().strip());
    }

    public String refine(String previousUserPrompt, List<String> errors) {
        StringBuilder sb = new StringBuilder(previousUserPrompt);
        sb.append("\n\n---\n");
        sb.append("Your previous response was REJECTED for these reasons:\n");
        for (String error : errors) {
            sb.append("- ").append(error).append('\n');
        }
        sb.append("Return ONLY a corrected single JSON object that fixes every issue above. ");
        sb.append("No prose, no markdown fences.");
        return sb.toString();
    }

    private static String orNone(List<String> values) {
        return (values == null || values.isEmpty()) ? "none detected" : String.join(", ", values);
    }

    private record KnowledgeContextView(IncidentContext context) {
        String pastIncidentsOrNone() {
            List<String> incidents = context.knowledge().relevantPastIncidents();
            if (incidents == null || incidents.isEmpty()) {
                return "none";
            }
            return String.join("\n\n", incidents);
        }
    }
}
