package com.unlimit.triage.llmagent.adapter.out.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.models.messages.ThinkingConfigAdaptive;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderException;
import com.unlimit.triage.llmagent.application.port.out.LlmProviderPort;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class AnthropicProviderAdapter implements LlmProviderPort {

    private static final long MAX_TOKENS = 8000L;

    private final AnthropicClient client;
    private final String model;
    private final OutputConfig.Effort effort;
    private final boolean strictSchema;

    public AnthropicProviderAdapter(AnthropicClient client,
                                    String model,
                                    String effort,
                                    boolean strictSchema) {
        this.client = client;
        this.model = model;
        this.effort = mapEffort(effort);
        this.strictSchema = strictSchema;
    }

    @Override
    public String complete(String system, String user) {
        try {
            OutputConfig.Builder outputConfig = OutputConfig.builder().effort(effort);
            if (strictSchema) {
                outputConfig.format(triageJsonFormat());
            }

            MessageCreateParams params = MessageCreateParams.builder()
                    .model(model)
                    .maxTokens(MAX_TOKENS)
                    .thinking(ThinkingConfigAdaptive.builder().build())
                    .outputConfig(outputConfig.build())
                    .system(system)
                    .addUserMessage(user)
                    .build();

            Message response = client.messages().create(params);

            return response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(TextBlock::text)
                    .collect(Collectors.joining());
        } catch (LlmProviderException e) {
            throw e;
        } catch (RuntimeException e) {

            throw new LlmProviderException("Anthropic provider call failed: " + e.getMessage(), e);
        }
    }

    private static OutputConfig.Effort mapEffort(String effort) {
        String e = effort == null ? "medium" : effort.trim().toLowerCase(Locale.ROOT);
        return switch (e) {
            case "low" -> OutputConfig.Effort.LOW;
            case "high" -> OutputConfig.Effort.HIGH;
            case "max" -> OutputConfig.Effort.MAX;
            default -> OutputConfig.Effort.MEDIUM;
        };
    }

    private static JsonOutputFormat triageJsonFormat() {
        Map<String, Object> stringType = Map.of("type", "string");
        Map<String, Object> nextSteps = Map.of("type", "array", "items", stringType);
        Map<String, Object> hypothesisItem = Map.of(
                "type", "object",
                "properties", Map.of(
                        "title", stringType,
                        "reasoning", stringType,
                        "next_steps", nextSteps),
                "required", List.of("title", "reasoning", "next_steps"),
                "additionalProperties", false);
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "category", stringType,
                        "summary", stringType,
                        "severity", Map.of("type", "string", "enum", List.of("low", "medium", "high")),
                        "hypotheses", Map.of("type", "array", "items", hypothesisItem)),
                "required", List.of("category", "summary", "severity", "hypotheses"),
                "additionalProperties", false);
        return JsonOutputFormat.builder().schema(JsonValue.from(schema)).build();
    }
}
