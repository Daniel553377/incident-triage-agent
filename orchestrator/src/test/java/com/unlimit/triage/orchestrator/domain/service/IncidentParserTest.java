package com.unlimit.triage.orchestrator.domain.service;

import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentParserTest {

    private final IncidentParser parser = new IncidentParser();

    @Test
    void extractsServicesProvidersCodesAndTimestamps() {
        String text = "payment-service shows timeouts calling PayGate at 12:05 UTC; "
                + "api-gateway returns 504 and some 500 errors.";

        ExtractedSignals signals = parser.parse(text);

        assertThat(signals.services()).contains("payment-service", "api-gateway");
        assertThat(signals.providers()).contains("PayGate");
        assertThat(signals.errorCodes()).contains("504", "500", "timeout");
        assertThat(signals.timestamps()).contains("12:05 UTC");
    }

    @Test
    void extractsAuthSignals() {
        ExtractedSignals signals = parser.parse("auth-service responds with 401 invalid token signatures");
        assertThat(signals.services()).containsExactly("auth-service");
        assertThat(signals.errorCodes()).containsExactly("401");
        assertThat(signals.providers()).isEmpty();
    }

    @Test
    void detectsSmtpAndSmsProviders() {
        ExtractedSignals signals = parser.parse("notification-service SMTP connection errors, SMS not delivered");
        assertThat(signals.services()).containsExactly("notification-service");
        assertThat(signals.providers()).contains("SMTP", "SMS");
    }

    @Test
    void handlesEmptyAndNullInput() {
        assertThat(parser.parse("").services()).isEmpty();
        ExtractedSignals fromNull = parser.parse(null);
        assertThat(fromNull.services()).isEmpty();
        assertThat(fromNull.errorCodes()).isEmpty();
        assertThat(fromNull.providers()).isEmpty();
        assertThat(fromNull.timestamps()).isEmpty();
    }
}
