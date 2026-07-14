package com.unlimit.triage.orchestrator.domain.model;

import java.util.List;

public record TriageResult(
        Category category,
        String summary,
        Severity severity,
        List<Hypothesis> hypotheses) {
}
