package com.unlimit.triage.orchestrator.domain.model;

public record IncidentContext(
        String incidentText,
        ExtractedSignals signals,
        KnowledgeContext knowledge) {
}
