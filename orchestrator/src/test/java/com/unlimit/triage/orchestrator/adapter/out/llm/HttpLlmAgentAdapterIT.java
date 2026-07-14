package com.unlimit.triage.orchestrator.adapter.out.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.unlimit.triage.orchestrator.application.port.out.LlmUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpClient;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpLlmAgentAdapterIT {

    private WireMockServer server;
    private final ObjectMapper mapper = new ObjectMapper();
    private HttpLlmAgentAdapter adapter;

    @BeforeEach
    void startServer() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        adapter = new HttpLlmAgentAdapter(server.baseUrl(), HttpClient.newHttpClient(), mapper, Duration.ofSeconds(5));
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void returnsTextAndSendsSystemAndUser() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(okJson("{\"text\":\"HELLO\"}")));

        assertThat(adapter.generate("sys", "user")).isEqualTo("HELLO");

        server.verify(postRequestedFor(urlEqualTo("/generate"))
                .withRequestBody(matchingJsonPath("$.system"))
                .withRequestBody(matchingJsonPath("$.user")));
    }

    @Test
    void mapsHttp500ToUnavailable() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(serverError()));

        assertThatThrownBy(() -> adapter.generate("s", "u"))
                .isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("HTTP 500");
    }

    @Test
    void mapsMissingTextFieldToUnavailable() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(okJson("{}")));

        assertThatThrownBy(() -> adapter.generate("s", "u"))
                .isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("missing string field 'text'");
    }

    @Test
    void mapsMalformedJsonToUnavailable() {
        server.stubFor(post(urlEqualTo("/generate")).willReturn(
                aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody("not json")));

        assertThatThrownBy(() -> adapter.generate("s", "u"))
                .isInstanceOf(LlmUnavailableException.class)
                .hasMessageContaining("invalid JSON");
    }

    @Test
    void mapsTimeoutToUnavailable() {
        server.stubFor(post(urlEqualTo("/generate"))
                .willReturn(okJson("{\"text\":\"x\"}").withFixedDelay(500)));
        HttpLlmAgentAdapter shortTimeout = new HttpLlmAgentAdapter(
                server.baseUrl(), HttpClient.newHttpClient(), mapper, Duration.ofMillis(100));

        assertThatThrownBy(() -> shortTimeout.generate("s", "u"))
                .isInstanceOf(LlmUnavailableException.class);
    }
}
