package com.unlimit.triage.orchestrator.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SeverityTest {

    @Test
    void fromLabel_acceptsKnownValuesCaseInsensitively() {
        assertThat(Severity.fromLabel("high")).contains(Severity.HIGH);
        assertThat(Severity.fromLabel(" LOW ")).contains(Severity.LOW);
        assertThat(Severity.fromLabel("Medium")).contains(Severity.MEDIUM);
    }

    @Test
    void fromLabel_rejectsUnknownOrNull() {
        assertThat(Severity.fromLabel("critical")).isEmpty();
        assertThat(Severity.fromLabel(null)).isEmpty();
        assertThat(Severity.fromLabel("")).isEmpty();
    }

    @Test
    void label_isLowercase() {
        assertThat(Severity.HIGH.label()).isEqualTo("high");
        assertThat(Severity.MEDIUM.label()).isEqualTo("medium");
        assertThat(Severity.LOW.label()).isEqualTo("low");
    }
}
