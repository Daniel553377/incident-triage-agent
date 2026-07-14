package com.unlimit.triage.orchestrator.application.port.out;

import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;

public interface KnowledgeBasePort {

    KnowledgeContext retrieve(String incidentText, ExtractedSignals signals);
}
