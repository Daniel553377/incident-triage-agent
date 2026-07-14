package com.unlimit.triage.orchestrator.domain.service;

import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IncidentParser {

    private static final List<String> KNOWN_SERVICES = List.of(
            "api-gateway", "auth-service", "payment-service",
            "billing-service", "notification-service", "reporting-service");

    private static final List<String> KNOWN_PROVIDERS = List.of(
            "paygate", "smtp", "sms");

    private static final Pattern ERROR_CODE = Pattern.compile("\\b([45]\\d{2})\\b");
    private static final Pattern TIMEOUT = Pattern.compile("\\btimeouts?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIMESTAMP =
            Pattern.compile("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\s?(?:UTC|GMT)?\\b", Pattern.CASE_INSENSITIVE);

    public ExtractedSignals parse(String incidentText) {
        String text = incidentText == null ? "" : incidentText;
        String lower = text.toLowerCase(Locale.ROOT);

        Set<String> services = new LinkedHashSet<>();
        for (String service : KNOWN_SERVICES) {
            if (lower.contains(service)) {
                services.add(service);
            }
        }

        Set<String> providers = new LinkedHashSet<>();
        for (String provider : KNOWN_PROVIDERS) {
            if (lower.contains(provider)) {
                providers.add(provider.toUpperCase(Locale.ROOT));
            }
        }

        if (lower.contains("paygate")) {
            providers.remove("PAYGATE");
            providers.add("PayGate");
        }

        Set<String> errorCodes = new LinkedHashSet<>();
        Matcher codeMatcher = ERROR_CODE.matcher(text);
        while (codeMatcher.find()) {
            errorCodes.add(codeMatcher.group(1));
        }
        if (TIMEOUT.matcher(text).find()) {
            errorCodes.add("timeout");
        }

        Set<String> timestamps = new LinkedHashSet<>();
        Matcher tsMatcher = TIMESTAMP.matcher(text);
        while (tsMatcher.find()) {
            String ts = tsMatcher.group().trim();
            if (!ts.isEmpty()) {
                timestamps.add(ts);
            }
        }

        return new ExtractedSignals(
                List.copyOf(services),
                List.copyOf(errorCodes),
                List.copyOf(providers),
                List.copyOf(timestamps));
    }
}
