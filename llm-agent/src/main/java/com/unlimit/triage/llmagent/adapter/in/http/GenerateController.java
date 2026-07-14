package com.unlimit.triage.llmagent.adapter.in.http;

import com.unlimit.triage.llmagent.application.port.in.GenerateTextUseCase;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderException;
import com.unlimit.triage.llmagent.domain.model.GenerationRequest;
import com.unlimit.triage.llmagent.domain.model.GenerationResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class GenerateController {

    private final GenerateTextUseCase useCase;

    public GenerateController(GenerateTextUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(path = "/generate",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public GenerationResult generate(@RequestBody GenerationRequest request) {
        return useCase.generate(request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleBadRequest(IllegalArgumentException e) {
        return Map.of("error", message(e));
    }

    @ExceptionHandler(LlmProviderException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public Map<String, String> handleProviderFailure(LlmProviderException e) {
        return Map.of("error", message(e));
    }

    private static String message(Exception e) {
        return e.getMessage() == null ? "unexpected error" : e.getMessage();
    }
}
