package com.unlimit.triage.llmagent.adapter.out.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnthropicProviderAdapterIT {

    private static final String MESSAGES_RESPONSE = """
            {
              "id": "msg_01",
              "type": "message",
              "role": "assistant",
              "model": "claude-opus-4-8",
              "content": [ { "type": "text", "text": "HELLO" } ],
              "stop_reason": "end_turn",
              "stop_sequence": null,
              "usage": { "input_tokens": 5, "output_tokens": 2 }
            }
            """;

    private WireMockServer server;

    @BeforeEach
    void startServer() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    private AnthropicClient client() {
        return AnthropicOkHttpClient.builder()
                .apiKey("test-key")
                .baseUrl(server.baseUrl())
                .maxRetries(0)
                .build();
    }

    @Test
    void returnsConcatenatedTextFromMessagesApi() {
        server.stubFor(post(urlPathEqualTo("/v1/messages")).willReturn(okJson(MESSAGES_RESPONSE)));
        AnthropicProviderAdapter adapter = new AnthropicProviderAdapter(client(), "claude-opus-4-8", "medium", false);

        assertThat(adapter.complete("system", "user")).contains("HELLO");
    }

    @Test
    void strictSchemaStillReturnsText() {
        server.stubFor(post(urlPathEqualTo("/v1/messages")).willReturn(okJson(MESSAGES_RESPONSE)));
        AnthropicProviderAdapter adapter = new AnthropicProviderAdapter(client(), "claude-opus-4-8", "high", true);

        assertThat(adapter.complete("system", "user")).contains("HELLO");
    }

    @Test
    void mapsProviderErrorToLlmProviderException() {
        server.stubFor(post(urlPathEqualTo("/v1/messages")).willReturn(serverError()));
        AnthropicProviderAdapter adapter = new AnthropicProviderAdapter(client(), "claude-opus-4-8", "medium", false);

        assertThatThrownBy(() -> adapter.complete("system", "user"))
                .isInstanceOf(LlmProviderException.class);
    }
}
