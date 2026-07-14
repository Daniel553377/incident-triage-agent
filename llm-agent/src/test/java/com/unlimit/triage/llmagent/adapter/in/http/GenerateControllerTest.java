package com.unlimit.triage.llmagent.adapter.in.http;

import com.unlimit.triage.llmagent.application.port.in.GenerateTextUseCase;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderException;
import com.unlimit.triage.llmagent.domain.model.GenerationRequest;
import com.unlimit.triage.llmagent.domain.model.GenerationResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GenerateControllerTest {

    private final GenerateTextUseCase useCase = mock(GenerateTextUseCase.class);
    private final GenerateController controller = new GenerateController(useCase);

    @Test
    void generateDelegatesToUseCase() {
        GenerationRequest request = new GenerationRequest("system", "user");
        when(useCase.generate(request)).thenReturn(new GenerationResult("hi"));

        assertThat(controller.generate(request).text()).isEqualTo("hi");
    }

    @Test
    void badRequestHandlerReturnsErrorBody() {
        assertThat(controller.handleBadRequest(new IllegalArgumentException("bad input")))
                .containsEntry("error", "bad input");
    }

    @Test
    void providerFailureHandlerReturnsErrorBody() {
        assertThat(controller.handleProviderFailure(new LlmProviderException("provider down")))
                .containsEntry("error", "provider down");
    }

    @Test
    void nullMessageIsRenderedSafely() {
        assertThat(controller.handleBadRequest(new IllegalArgumentException((String) null)))
                .containsEntry("error", "unexpected error");
    }
}
