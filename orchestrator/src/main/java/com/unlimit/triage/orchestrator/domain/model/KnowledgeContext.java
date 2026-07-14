package com.unlimit.triage.orchestrator.domain.model;

import java.util.List;

public record KnowledgeContext(
        String serviceCatalog,
        List<String> relevantPastIncidents) {
}
