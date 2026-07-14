package com.unlimit.triage.llmagent.config;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiKeyResolverTest {

    private static Function<String, String> env(Map<String, String> map) {
        return map::get;
    }

    @Test
    void secretFileTakesPrecedenceOverEnv() {
        Function<String, String> env = env(Map.of(
                "ANTHROPIC_API_KEY_FILE", "/run/secrets/anthropic_api_key",
                "ANTHROPIC_API_KEY", "env-key"));

        String key = ApiKeyResolver.resolve(env, path -> "  file-key \n");

        assertThat(key).isEqualTo("file-key");
    }

    @Test
    void blankSecretFileFallsBackToEnv() {
        Function<String, String> env = env(Map.of(
                "ANTHROPIC_API_KEY_FILE", "/run/secrets/anthropic_api_key",
                "ANTHROPIC_API_KEY", "env-key"));

        assertThat(ApiKeyResolver.resolve(env, path -> "   ")).isEqualTo("env-key");
    }

    @Test
    void nullSecretFileContentFallsBackToEnv() {
        Function<String, String> env = env(Map.of(
                "ANTHROPIC_API_KEY_FILE", "/run/secrets/anthropic_api_key",
                "ANTHROPIC_API_KEY", "env-key"));

        assertThat(ApiKeyResolver.resolve(env, path -> null)).isEqualTo("env-key");
    }

    @Test
    void usesEnvWhenNoFileConfigured() {
        Function<String, String> env = env(Map.of("ANTHROPIC_API_KEY", "env-key"));

        String key = ApiKeyResolver.resolve(env, path -> {
            throw new AssertionError("file reader should not be called");
        });

        assertThat(key).isEqualTo("env-key");
    }

    @Test
    void failsFastWhenNothingConfigured() {
        assertThatThrownBy(() -> ApiKeyResolver.resolve(env(Map.of()), path -> null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");
    }
}
