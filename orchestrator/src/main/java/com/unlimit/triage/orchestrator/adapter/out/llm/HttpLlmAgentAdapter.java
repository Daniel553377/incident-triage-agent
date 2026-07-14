package com.unlimit.triage.orchestrator.adapter.out.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.out.LlmPort;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public class HttpLlmAgentAdapter implements LlmPort {

    private final String generateUrl;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;
    private final Duration requestTimeout;

    public HttpLlmAgentAdapter(String baseUrl, HttpClient httpClient, ObjectMapper mapper, Duration requestTimeout) {
        String normalized = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.generateUrl = normalized + "/generate";
        this.httpClient = httpClient;
        this.mapper = mapper;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public String generate(String system, String user) {
        byte[] body = serialize(system, user);
        HttpRequest request = HttpRequest.newBuilder(URI.create(generateUrl))
                .timeout(requestTimeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new LlmUnavailableException("failed to reach llm-agent at " + generateUrl + ": " + describe(e), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("interrupted while calling llm-agent at " + generateUrl, e);
        }

        if (response.statusCode() != 200) {
            throw new LlmUnavailableException(
                    "llm-agent returned HTTP " + response.statusCode() + ": " + response.body());
        }
        return extractText(response.body());
    }

    private byte[] serialize(String system, String user) {
        try {
            return mapper.writeValueAsBytes(Map.of(
                    "system", system == null ? "" : system,
                    "user", user == null ? "" : user));
        } catch (IOException e) {
            throw new LlmUnavailableException("failed to serialize request: " + e.getMessage(), e);
        }
    }

    private static String describe(Throwable t) {
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    private String extractText(String responseBody) {
        try {
            JsonNode node = mapper.readTree(responseBody);
            JsonNode text = node.get("text");
            if (text == null || !text.isTextual()) {
                throw new LlmUnavailableException("llm-agent response missing string field 'text'");
            }
            return text.asText();
        } catch (IOException e) {
            throw new LlmUnavailableException("invalid JSON from llm-agent: " + e.getMessage(), e);
        }
    }
}
