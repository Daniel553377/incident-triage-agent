package com.unlimit.triage.orchestrator.domain.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResponseParserTest {

    private final ResponseParser parser = new ResponseParser();

    @Test
    void parsesRawJson() {
        JsonNode node = parser.parse("{\"a\":1,\"b\":\"x\"}");
        assertThat(node.get("a").asInt()).isEqualTo(1);
        assertThat(node.get("b").asText()).isEqualTo("x");
    }

    @Test
    void parsesJsonInsideMarkdownFences() {
        String raw = "Here is the result:\n```json\n{\"ok\":true}\n```\n";
        assertThat(parser.parse(raw).get("ok").asBoolean()).isTrue();
    }

    @Test
    void parsesJsonWrappedInProse() {
        String raw = "Sure! {\"n\":42} Hope that helps.";
        assertThat(parser.parse(raw).get("n").asInt()).isEqualTo(42);
    }

    @Test
    void toleratesTrailingCommas() {
        assertThat(parser.parse("{\"a\":1,}").get("a").asInt()).isEqualTo(1);
    }

    @Test
    void respectsBracesInsideStrings() {
        JsonNode node = parser.parse("{\"pattern\":\"}{ not a brace\"}");
        assertThat(node.get("pattern").asText()).isEqualTo("}{ not a brace");
    }

    @Test
    void throwsWhenNoJsonObjectPresent() {
        assertThatThrownBy(() -> parser.parse("sorry, I cannot help with that"))
                .isInstanceOf(ResponseParseException.class)
                .hasMessageContaining("no JSON object");
    }

    @Test
    void throwsOnEmptyOrNull() {
        assertThatThrownBy(() -> parser.parse("")).isInstanceOf(ResponseParseException.class);
        assertThatThrownBy(() -> parser.parse("   ")).isInstanceOf(ResponseParseException.class);
        assertThatThrownBy(() -> parser.parse(null)).isInstanceOf(ResponseParseException.class);
    }

    @Test
    void throwsOnMalformedJson() {
        assertThatThrownBy(() -> parser.parse("{ this is not valid }"))
                .isInstanceOf(ResponseParseException.class)
                .hasMessageContaining("malformed JSON");
    }
}
