package com.unlimit.triage.orchestrator.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryTest {

    @Test
    void fromLabel_matchesTaxonomyCaseInsensitively() {
        assertThat(Category.fromLabel("External payment provider issue"))
                .contains(Category.EXTERNAL_PAYMENT_PROVIDER_ISSUE);
        assertThat(Category.fromLabel("  user authentication errors  "))
                .contains(Category.USER_AUTHENTICATION_ERRORS);
        assertThat(Category.fromLabel("other")).contains(Category.OTHER);
    }

    @Test
    void fromLabel_rejectsUnknownOrNull() {
        assertThat(Category.fromLabel("Kernel panic")).isEmpty();
        assertThat(Category.fromLabel(null)).isEmpty();
    }

    @Test
    void allLabels_listsEveryCategory() {
        assertThat(Category.allLabels())
                .containsExactlyInAnyOrder(
                        "External payment provider issue",
                        "DB degradation caused by reporting",
                        "Notification delivery issue",
                        "User authentication errors",
                        "Other");
    }

    @Test
    void label_returnsDisplayString() {
        assertThat(Category.NOTIFICATION_DELIVERY_ISSUE.label()).isEqualTo("Notification delivery issue");
    }
}
