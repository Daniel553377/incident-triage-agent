package com.unlimit.triage.llmagent.application;

import com.unlimit.triage.llmagent.application.port.out.LlmProviderPort;
import com.unlimit.triage.llmagent.domain.model.GenerationRequest;
import com.unlimit.triage.llmagent.domain.model.GenerationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GenerateTextServiceTest {

    private final LlmProviderPort provider = mock(LlmProviderPort.class);
    private final GenerateTextService service = new GenerateTextService(provider);

    @Test
    void delegatesToProviderAndWrapsText() {
        when(provider.complete("system", "user prompt")).thenReturn("model output");

        GenerationResult result = service.generate(new GenerationRequest("system", "user prompt"));

        assertThat(result.text()).isEqualTo("model output");
    }

    @Test
    void nullSystemIsNormalizedToEmpty() {
        when(provider.complete("", "u")).thenReturn("x");

        GenerationResult result = service.generate(new GenerationRequest(null, "u"));

        assertThat(result.text()).isEqualTo("x");
        verify(provider).complete("", "u");
    }

    @Test
    void rejectsBlankUserPrompt() {
        assertThatThrownBy(() -> service.generate(new GenerationRequest("s", "   ")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullRequest() {
        assertThatThrownBy(() -> service.generate(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
