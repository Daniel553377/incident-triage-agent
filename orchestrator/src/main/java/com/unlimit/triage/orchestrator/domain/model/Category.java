package com.unlimit.triage.orchestrator.domain.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum Category {
    EXTERNAL_PAYMENT_PROVIDER_ISSUE("External payment provider issue"),
    DB_DEGRADATION_FROM_REPORTING("DB degradation caused by reporting"),
    NOTIFICATION_DELIVERY_ISSUE("Notification delivery issue"),
    USER_AUTHENTICATION_ERRORS("User authentication errors"),
    OTHER("Other");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    public static Optional<Category> fromLabel(String label) {
        if (label == null) {
            return Optional.empty();
        }
        String normalized = label.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(c -> c.label.toLowerCase(Locale.ROOT).equals(normalized))
                .findFirst();
    }

    public static List<String> allLabels() {
        return Arrays.stream(values()).map(Category::label).toList();
    }
}
