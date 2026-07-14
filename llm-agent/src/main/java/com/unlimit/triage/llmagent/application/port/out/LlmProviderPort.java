package com.unlimit.triage.llmagent.application.port.out;

public interface LlmProviderPort {

    String complete(String system, String user);
}
