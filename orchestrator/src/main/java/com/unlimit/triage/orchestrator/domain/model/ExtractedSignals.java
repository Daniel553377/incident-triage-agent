package com.unlimit.triage.orchestrator.domain.model;

import java.util.List;

public record ExtractedSignals(
        List<String> services,
        List<String> errorCodes,
        List<String> providers,
        List<String> timestamps) {
}
