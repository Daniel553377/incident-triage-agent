package com.unlimit.triage.orchestrator.domain.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.unlimit.triage.orchestrator.domain.model.Category;
import com.unlimit.triage.orchestrator.domain.model.Hypothesis;
import com.unlimit.triage.orchestrator.domain.model.Severity;
import com.unlimit.triage.orchestrator.domain.model.TriageResult;

import java.util.ArrayList;
import java.util.List;

public class ResultValidator {

    private static final int MIN_HYPOTHESES = 1;
    private static final int MAX_HYPOTHESES = 3;
    private static final int MIN_STEPS = 2;
    private static final int MAX_STEPS = 3;
    private static final double MAX_NON_ENGLISH_RATIO = 0.15;

    public List<String> validate(JsonNode node) {
        List<String> errors = new ArrayList<>();
        if (node == null || !node.isObject()) {
            errors.add("response is not a JSON object");
            return errors;
        }

        validateCategory(node.get("category"), errors);
        if (!isNonBlankText(node.get("summary"))) {
            errors.add("'summary' is missing or empty");
        }
        validateSeverity(node.get("severity"), errors);
        validateHypotheses(node.get("hypotheses"), errors);

        if (!isEnglish(collectText(node))) {
            errors.add("response must be written in English");
        }
        return errors;
    }

    public TriageResult toResult(JsonNode node) {
        Category category = Category.fromLabel(node.get("category").asText()).orElse(Category.OTHER);
        Severity severity = Severity.fromLabel(node.get("severity").asText()).orElse(Severity.MEDIUM);
        String summary = node.get("summary").asText();

        List<Hypothesis> hypotheses = new ArrayList<>();
        for (JsonNode h : node.get("hypotheses")) {
            List<String> steps = new ArrayList<>();
            for (JsonNode step : h.get("next_steps")) {
                steps.add(step.asText());
            }
            hypotheses.add(new Hypothesis(h.get("title").asText(), h.get("reasoning").asText(), steps));
        }
        return new TriageResult(category, summary, severity, hypotheses);
    }

    private void validateCategory(JsonNode category, List<String> errors) {
        if (!isNonBlankText(category)) {
            errors.add("'category' is missing or empty");
        } else if (Category.fromLabel(category.asText()).isEmpty()) {
            errors.add("'category' must be exactly one of: " + String.join(", ", Category.allLabels())
                    + " (got: '" + category.asText() + "')");
        }
    }

    private void validateSeverity(JsonNode severity, List<String> errors) {
        if (!isNonBlankText(severity)) {
            errors.add("'severity' is missing or empty");
        } else if (Severity.fromLabel(severity.asText()).isEmpty()) {
            errors.add("'severity' must be one of: low, medium, high (got: '" + severity.asText() + "')");
        }
    }

    private void validateHypotheses(JsonNode hypotheses, List<String> errors) {
        if (hypotheses == null || !hypotheses.isArray()) {
            errors.add("'hypotheses' must be an array");
            return;
        }
        int count = hypotheses.size();
        if (count < MIN_HYPOTHESES || count > MAX_HYPOTHESES) {
            errors.add("'hypotheses' must contain " + MIN_HYPOTHESES + " to " + MAX_HYPOTHESES
                    + " items (got: " + count + ")");
        }
        for (int i = 0; i < count; i++) {
            validateHypothesis(hypotheses.get(i), "hypothesis " + (i + 1), errors);
        }
    }

    private void validateHypothesis(JsonNode hypothesis, String prefix, List<String> errors) {
        if (hypothesis == null || !hypothesis.isObject()) {
            errors.add(prefix + " is not an object");
            return;
        }
        if (!isNonBlankText(hypothesis.get("title"))) {
            errors.add(prefix + ": 'title' is missing or empty");
        }
        if (!isNonBlankText(hypothesis.get("reasoning"))) {
            errors.add(prefix + ": 'reasoning' is missing or empty");
        }
        JsonNode steps = hypothesis.get("next_steps");
        if (steps == null || !steps.isArray()) {
            errors.add(prefix + ": 'next_steps' must be an array");
            return;
        }
        int stepCount = steps.size();
        if (stepCount < MIN_STEPS || stepCount > MAX_STEPS) {
            errors.add(prefix + ": 'next_steps' must contain " + MIN_STEPS + " to " + MAX_STEPS
                    + " items (got: " + stepCount + ")");
        }
        for (int j = 0; j < stepCount; j++) {
            if (!isNonBlankText(steps.get(j))) {
                errors.add(prefix + ": next step " + (j + 1) + " is empty");
            }
        }
    }

    private static boolean isNonBlankText(JsonNode node) {
        return node != null && node.isTextual() && !node.asText().isBlank();
    }

    private static String collectText(JsonNode node) {
        StringBuilder sb = new StringBuilder();
        appendText(sb, node.get("summary"));
        JsonNode hypotheses = node.get("hypotheses");
        if (hypotheses != null && hypotheses.isArray()) {
            for (JsonNode h : hypotheses) {
                if (h != null && h.isObject()) {
                    appendText(sb, h.get("title"));
                    appendText(sb, h.get("reasoning"));
                    JsonNode steps = h.get("next_steps");
                    if (steps != null && steps.isArray()) {
                        for (JsonNode step : steps) {
                            appendText(sb, step);
                        }
                    }
                }
            }
        }
        return sb.toString();
    }

    private static void appendText(StringBuilder sb, JsonNode node) {
        if (node != null && node.isTextual()) {
            sb.append(node.asText()).append(' ');
        }
    }

    static boolean isEnglish(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        long letters = 0;
        long nonLatinLetters = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (c > 0x024F) {

                    nonLatinLetters++;
                }
            }
        }
        if (letters == 0) {
            return true;
        }
        return (double) nonLatinLetters / letters < MAX_NON_ENGLISH_RATIO;
    }
}
