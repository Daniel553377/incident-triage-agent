package com.unlimit.triage.orchestrator.application.port.in;

import com.unlimit.triage.orchestrator.domain.model.TriageResult;

public interface TriageIncidentUseCase {

    TriageResult triage(String incidentText);
}
