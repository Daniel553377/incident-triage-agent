package com.unlimit.triage.orchestrator.adapter.in.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.Hypothesis;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CliRunnerTest {

    private final TriageIncidentUseCase useCase = mock(TriageIncidentUseCase.class);
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;

    @BeforeEach
    void redirectStreams() {
        System.setOut(new PrintStream(new ByteArrayOutputStream()));
        System.setErr(new PrintStream(new ByteArrayOutputStream()));
    }

    @AfterEach
    void restoreStreams() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    @Test
    void delegatesToCliAdapterAndExposesExitCode() {
        when(useCase.triage(anyString())).thenReturn(new TriageResult(
                Category.OTHER, "s", Severity.LOW, List.of(new Hypothesis("t", "r", List.of("a", "b")))));

        CliRunner runner = new CliRunner(useCase, new ObjectMapper());
        runner.run("--text", "some incident");

        assertThat(runner.getExitCode()).isZero();
    }

    @Test
    void reportsNonZeroExitCodeOnBadUsage() {
        CliRunner runner = new CliRunner(useCase, new ObjectMapper());
        runner.run("--unknown-flag");
        assertThat(runner.getExitCode()).isEqualTo(2);
    }
}
