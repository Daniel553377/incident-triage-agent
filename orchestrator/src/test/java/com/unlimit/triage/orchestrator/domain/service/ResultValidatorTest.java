package com.unlimit.triage.orchestrator.domain.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResultValidatorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final ResultValidator validator = new ResultValidator();

    private static final String VALID = """
            {
              "category": "External payment provider issue",
              "summary": "PayGate is timing out, affecting card payments; high impact.",
              "severity": "high",
              "hypotheses": [
                {
                  "title": "PayGate outage",
                  "reasoning": "Only PayGate calls time out; other services are stable.",
                  "next_steps": ["Check the PayGate status page", "Compare error rates across providers"]
                }
              ]
            }
            """;

    private static JsonNode node(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void validPayloadHasNoErrors() {
        assertThat(validator.validate(node(VALID))).isEmpty();
    }

    @Test
    void toResultMapsAllFields() {
        TriageResult result = validator.toResult(node(VALID));
        assertThat(result.category()).isEqualTo(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
        assertThat(result.severity()).isEqualTo(Severity.HIGH);
        assertThat(result.summary()).contains("PayGate");
        assertThat(result.hypotheses()).hasSize(1);
        assertThat(result.hypotheses().get(0).nextSteps()).hasSize(2);
    }

    @Test
    void rejectsNonObject() {
        assertThat(validator.validate(node("[]"))).contains("response is not a JSON object");
    }

    @Test
    void rejectsMissingCategory() {
        String json = VALID.replace("\"category\": \"External payment provider issue\",", "");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'category' is missing"));
    }

    @Test
    void rejectsUnknownCategory() {
        String json = VALID.replace("External payment provider issue", "Kernel panic");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("must be exactly one of"));
    }

    @Test
    void rejectsMissingSummary() {
        String json = VALID.replace(
                "\"summary\": \"PayGate is timing out, affecting card payments; high impact.\",", "");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'summary' is missing"));
    }

    @Test
    void rejectsUnknownSeverity() {
        String json = VALID.replace("\"severity\": \"high\"", "\"severity\": \"critical\"");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("must be one of: low, medium, high"));
    }

    @Test
    void rejectsNonTextualSeverity() {
        String json = VALID.replace("\"severity\": \"high\"", "\"severity\": 3");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'severity' is missing or empty"));
    }

    @Test
    void rejectsHypothesesNotArray() {
        String json = VALID.replaceFirst("\"hypotheses\": \\[[\\s\\S]*\\]", "\"hypotheses\": {}");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'hypotheses' must be an array"));
    }

    @Test
    void rejectsTooManyHypotheses() {
        String one = """
                {"title":"t","reasoning":"r","next_steps":["a","b"]}""";
        String json = VALID.replaceFirst("\"hypotheses\": \\[[\\s\\S]*\\]",
                "\"hypotheses\": [" + one + "," + one + "," + one + "," + one + "]");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("1 to 3 items"));
    }

    @Test
    void rejectsWrongNextStepsCountAndEmptyStep() {
        String json = VALID.replaceFirst("\"next_steps\": \\[[^\\]]*\\]", "\"next_steps\": [\"only-one\"]");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'next_steps' must contain 2 to 3"));

        String emptyStep = VALID.replaceFirst("\"next_steps\": \\[[^\\]]*\\]",
                "\"next_steps\": [\"ok\", \"   \"]");
        assertThat(validator.validate(node(emptyStep))).anyMatch(e -> e.contains("next step 2 is empty"));
    }

    @Test
    void rejectsMissingHypothesisFields() {
        String json = VALID.replaceFirst(
                "\\{\\s*\"title\": \"PayGate outage\",[\\s\\S]*?\\]\\s*\\}",
                "{\"next_steps\":[\"a\",\"b\"]}");
        assertThat(validator.validate(node(json)))
                .anyMatch(e -> e.contains("'title' is missing"))
                .anyMatch(e -> e.contains("'reasoning' is missing"));
    }

    @Test
    void rejectsNonObjectHypothesis() {
        String json = VALID.replaceFirst("\"hypotheses\": \\[[\\s\\S]*\\]", "\"hypotheses\": [\"not-an-object\"]");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("hypothesis 1 is not an object"));
    }

    @Test
    void rejectsNextStepsNotArray() {
        String json = VALID.replaceFirst("\"next_steps\": \\[[^\\]]*\\]", "\"next_steps\": \"a, b\"");
        assertThat(validator.validate(node(json))).anyMatch(e -> e.contains("'next_steps' must be an array"));
    }

    @Test
    void rejectsNonEnglishResponse() {
        String russian = """
                {
                  "category": "External payment provider issue",
                  "severity": "high",
                  "summary": "Внешний провайдер PayGate не отвечает вовремя, массовые сбои оплаты картой.",
                  "hypotheses": [
                    {
                      "title": "Сбой на стороне PayGate",
                      "reasoning": "Тайм-ауты наблюдаются только при вызове PayGate.",
                      "next_steps": ["Проверить страницу статуса PayGate", "Сравнить метрики ошибок"]
                    }
                  ]
                }
                """;
        assertThat(validator.validate(node(russian))).contains("response must be written in English");
    }

    @Test
    void isEnglishHeuristic() {
        assertThat(ResultValidator.isEnglish(null)).isTrue();
        assertThat(ResultValidator.isEnglish("   ")).isTrue();
        assertThat(ResultValidator.isEnglish("Payments are failing")).isTrue();
        assertThat(ResultValidator.isEnglish("PayGate 12:05")).isTrue();
        assertThat(ResultValidator.isEnglish("массовые сбои оплаты картой")).isFalse();
    }
}
