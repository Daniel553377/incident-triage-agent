package com.unlimit.triage.llmagent.application;

import com.unlimit.triage.llmagent.application.port.in.GenerateTextUseCase;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderPort;
import com.unlimit.triage.llmagent.domain.model.GenerationRequest;
import com.unlimit.triage.llmagent.domain.model.GenerationResult;

public class GenerateTextService implements GenerateTextUseCase {

    private final LlmProviderPort provider;

    public GenerateTextService(LlmProviderPort provider) {
        this.provider = provider;
    }

    @Override
    public GenerationResult generate(GenerationRequest request) {
        if (request == null || isBlank(request.user())) {
            throw new IllegalArgumentException("'user' prompt must not be blank");
        }
        String system = request.system() == null ? "" : request.system();
        String text = provider.complete(system, request.user());
        return new GenerationResult(text);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
