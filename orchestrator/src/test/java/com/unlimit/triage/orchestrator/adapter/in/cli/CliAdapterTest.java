package com.unlimit.triage.orchestrator.adapter.in.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.Hypothesis;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CliAdapterTest {

    private static final TriageResult SAMPLE = new TriageResult(
            Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE, "summary", Severity.HIGH,
            List.of(new Hypothesis("t", "r", List.of("a", "b"))));

    private final TriageIncidentUseCase useCase = mock(TriageIncidentUseCase.class);
    private final CliAdapter cli = new CliAdapter(useCase, new ObjectMapper());

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String[] args, String stdin) {
        InputStream in = new ByteArrayInputStream(stdin.getBytes(StandardCharsets.UTF_8));
        return cli.run(args, in, new PrintStream(out), new PrintStream(err));
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void textFlagTriagesAndPrintsJson() {
        when(useCase.triage("card payments failing")).thenReturn(SAMPLE);

        int code = run(new String[]{"--text", "card payments failing"}, "");

        assertThat(code).isZero();
        assertThat(out()).contains("\"category\"").contains("External payment provider issue");
    }

    @Test
    void fileFlagReadsIncidentFromFile() throws Exception {
        Path file = Files.createTempFile("incident", ".txt");
        Files.writeString(file, "incident from file");
        when(useCase.triage(anyString())).thenReturn(SAMPLE);

        int code = run(new String[]{"--file", file.toString()}, "");

        assertThat(code).isZero();
        assertThat(out()).contains("External payment provider issue");
        Files.deleteIfExists(file);
    }

    @Test
    void readsStdinWhenNoArgs() {
        when(useCase.triage(anyString())).thenReturn(SAMPLE);
        assertThat(run(new String[]{}, "incident on stdin")).isZero();
    }

    @Test
    void dashReadsStdin() {
        when(useCase.triage(anyString())).thenReturn(SAMPLE);
        assertThat(run(new String[]{"-"}, "incident on stdin")).isZero();
    }

    @Test
    void helpPrintsUsage() {
        int code = run(new String[]{"--help"}, "");
        assertThat(code).isZero();
        assertThat(out()).contains("Usage");
    }

    @Test
    void emptyInputReturnsUsageError() {
        int code = run(new String[]{}, "");
        assertThat(code).isEqualTo(2);
        assertThat(err()).contains("no incident text provided");
    }

    @Test
    void unknownArgReturnsUsageError() {
        int code = run(new String[]{"--bogus"}, "");
        assertThat(code).isEqualTo(2);
        assertThat(err()).contains("unexpected argument");
    }

    @Test
    void textFlagWithoutValueReturnsUsageError() {
        int code = run(new String[]{"--text"}, "");
        assertThat(code).isEqualTo(2);
        assertThat(err()).contains("requires a value");
    }

    @Test
    void fileNotFoundReturnsUsageError() {
        int code = run(new String[]{"--file", "/no/such/file.xyz"}, "");
        assertThat(code).isEqualTo(2);
        assertThat(err()).contains("cannot read file");
    }

    @Test
    void llmUnavailableReturnsInfraError() {
        when(useCase.triage(anyString())).thenThrow(new LlmUnavailableException("agent down"));
        int code = run(new String[]{"--text", "x"}, "");
        assertThat(code).isEqualTo(1);
        assertThat(err()).contains("llm-agent unavailable");
    }

    @Test
    void genericErrorReturnsExitOne() {
        when(useCase.triage(anyString())).thenThrow(new RuntimeException("boom"));
        int code = run(new String[]{"--text", "x"}, "");
        assertThat(code).isEqualTo(1);
        assertThat(err()).contains("boom");
    }
}
