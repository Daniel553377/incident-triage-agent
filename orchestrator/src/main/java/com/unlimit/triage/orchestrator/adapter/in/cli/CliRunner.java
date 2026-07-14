package com.unlimit.triage.orchestrator.adapter.in.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

@Component
public class CliRunner implements CommandLineRunner, ExitCodeGenerator {

    private final CliAdapter cliAdapter;
    private int exitCode;

    public CliRunner(TriageIncidentUseCase useCase, ObjectMapper mapper) {
        this.cliAdapter = new CliAdapter(useCase, mapper);
    }

    @Override
    public void run(String... args) {
        this.exitCode = cliAdapter.run(args, System.in, System.out, System.err);
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
