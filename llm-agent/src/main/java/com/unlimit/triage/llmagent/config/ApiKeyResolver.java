package com.unlimit.triage.llmagent.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

public final class ApiKeyResolver {

    private ApiKeyResolver() {
    }

    public static String resolveFromSystem() {
        return resolve(System::getenv, ApiKeyResolver::readFile);
    }

    public static String resolve(Function<String, String> env, Function<String, String> fileReader) {
        String filePath = trimToNull(env.apply("ANTHROPIC_API_KEY_FILE"));
        if (filePath != null) {
            String fromFile = trimToNull(fileReader.apply(filePath));
            if (fromFile != null) {
                return fromFile;
            }
        }
        String fromEnv = trimToNull(env.apply("ANTHROPIC_API_KEY"));
        if (fromEnv != null) {
            return fromEnv;
        }
        throw new IllegalStateException(
                "Anthropic API key is not configured. Provide ANTHROPIC_API_KEY_FILE "
                        + "(preferred, a mounted secret) or ANTHROPIC_API_KEY.");
    }

    private static String readFile(String path) {
        try {
            return Files.readString(Path.of(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Cannot read ANTHROPIC_API_KEY_FILE at " + path + ": " + e.getMessage(), e);
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
