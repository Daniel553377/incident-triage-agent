package com.unlimit.triage.llmagent.application.port.in;

import com.unlimit.triage.llmagent.domain.model.GenerationRequest;
import com.unlimit.triage.llmagent.domain.model.GenerationResult;

public interface GenerateTextUseCase {

    GenerationResult generate(GenerationRequest request);
}
