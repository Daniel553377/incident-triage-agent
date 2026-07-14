package com.unlimit.triage.orchestrator.domain.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;

public class ResponseParser {

    private final JsonMapper mapper = JsonMapper.builder()
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
            .build();

    public JsonNode parse(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            throw new ResponseParseException("empty model response");
        }
        String json = firstBalancedObject(rawText);
        if (json == null) {
            throw new ResponseParseException("no JSON object found in model response");
        }
        try {
            return mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new ResponseParseException("malformed JSON: " + e.getOriginalMessage());
        }
    }

    private static String firstBalancedObject(String s) {
        int start = s.indexOf('{');
        if (start < 0) {
            return null;
        }
        int depth = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inString) {
                if (escape) {
                    escape = false;
                } else if (c == '\\') {
                    escape = true;
                } else if (c == '"') {
                    inString = false;
                }
            } else if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return s.substring(start, i + 1);
                }
            }
        }
        return null;
    }
}
