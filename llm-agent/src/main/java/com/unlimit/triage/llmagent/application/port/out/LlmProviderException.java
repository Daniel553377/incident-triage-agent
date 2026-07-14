package com.unlimit.triage.llmagent.application.port.out;

public class LlmProviderException extends RuntimeException {

    public LlmProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public LlmProviderException(String message) {
        super(message);
    }
}
