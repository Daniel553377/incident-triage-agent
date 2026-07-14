package com.unlimit.triage.orchestrator.application.port.out;

public interface LlmPort {

    String generate(String system, String user);
}
