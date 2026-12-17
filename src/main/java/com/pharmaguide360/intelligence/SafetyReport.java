package com.pharmaguide360.intelligence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Aggregated result of a safety intelligence check across one or more medicines.
 */
public final class SafetyReport {
    public static final String EDUCATIONAL_DISCLAIMER =
            "Educational sample rule check only; NOT medically validated clinical advice. "
            + "Always consult a qualified doctor or pharmacist.";

    private final List<SafetyAlert> alerts;
    private final String disclaimer;

    public SafetyReport(List<SafetyAlert> alerts) {
        this(alerts, EDUCATIONAL_DISCLAIMER);
    }

    public SafetyReport(List<SafetyAlert> alerts, String disclaimer) {
        this.alerts = alerts == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(alerts));
        this.disclaimer = Objects.requireNonNull(disclaimer, "Disclaimer is required.");
    }

    public List<SafetyAlert> getAlerts() {
        return alerts;
    }

    public String getDisclaimer() {
        return disclaimer;
    }

    public boolean hasAlerts() {
        return !alerts.isEmpty();
    }

    public boolean hasHighSeverityAlerts() {
        return alerts.stream().anyMatch(a -> a.getSeverity() == AlertSeverity.HIGH);
    }

    public List<SafetyAlert> getAlertsByCategory(AlertCategory category) {
        List<SafetyAlert> filtered = new ArrayList<>();
        for (SafetyAlert alert : alerts) {
            if (alert.getCategory() == category) {
                filtered.add(alert);
            }
        }
        return Collections.unmodifiableList(filtered);
    }
}
