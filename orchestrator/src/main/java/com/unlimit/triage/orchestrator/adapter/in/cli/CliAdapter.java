package com.unlimit.triage.orchestrator.adapter.in.cli;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.in.TriageIncidentUseCase;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class CliAdapter {

    private final TriageIncidentUseCase useCase;
    private final ObjectMapper mapper;

    public CliAdapter(TriageIncidentUseCase useCase, ObjectMapper mapper) {
        this.useCase = useCase;
        this.mapper = mapper;
    }

    public int run(String[] args, InputStream stdin, PrintStream out, PrintStream err) {
        if (hasFlag(args, "--help") || hasFlag(args, "-h")) {
            printUsage(out);
            return 0;
        }

        String incident;
        try {
            incident = resolveIncident(args, stdin);
        } catch (CliInputException e) {
            err.println("error: " + e.getMessage());
            printUsage(err);
            return 2;
        }

        if (incident == null || incident.isBlank()) {
            err.println("error: no incident text provided");
            printUsage(err);
            return 2;
        }

        try {
            TriageResult result = useCase.triage(incident);
            out.println(toPrettyJson(result));
            return 0;
        } catch (LlmUnavailableException e) {
            err.println("error: llm-agent unavailable: " + e.getMessage());
            return 1;
        } catch (RuntimeException e) {
            err.println("error: " + e.getMessage());
            return 1;
        }
    }

    private String resolveIncident(String[] args, InputStream stdin) {
        if (args.length == 0) {
            return readStream(stdin);
        }
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--text" -> {
                    return requireValue(args, i, "--text");
                }
                case "--file" -> {
                    return readFile(requireValue(args, i, "--file"));
                }
                case "-" -> {
                    return readStream(stdin);
                }
                default -> throw new CliInputException("unexpected argument: " + args[i]);
            }
        }
        return null;
    }

    private static String requireValue(String[] args, int flagIndex, String flag) {
        if (flagIndex + 1 >= args.length) {
            throw new CliInputException(flag + " requires a value");
        }
        return args[flagIndex + 1];
    }

    private static String readFile(String path) {
        try {
            return Files.readString(Path.of(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new CliInputException("cannot read file '" + path + "': " + e.getMessage());
        }
    }

    private static String readStream(InputStream in) {
        try {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new CliInputException("cannot read stdin: " + e.getMessage());
        }
    }

    private String toPrettyJson(TriageResult result) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize triage result", e);
        }
    }

    private static boolean hasFlag(String[] args, String flag) {
        for (String arg : args) {
            if (arg.equals(flag)) {
                return true;
            }
        }
        return false;
    }

    private static void printUsage(PrintStream stream) {
        stream.println("""
                Incident Triage — classify a production incident into a structured JSON verdict.

                Usage:
                  --text "<incident description>"   triage the given text
                  --file <path>                     triage the incident read from a file
                  -                                  read the incident from stdin
                  (no args)                          read the incident from stdin
                  --help, -h                         show this help

                Output: a JSON object { category, summary, severity, hypotheses[] } on stdout.""");
    }

    private static final class CliInputException extends RuntimeException {
        CliInputException(String message) {
            super(message);
        }
    }
}
