package com.pharmaguide360.intelligence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Structured warning produced by {@link SafetyIntelligenceEngine}.
 */
public final class SafetyAlert {
    private final AlertCategory category;
    private final AlertSeverity severity;
    private final String message;
    private final List<Integer> affectedMedicineIds;
    private final String ruleSource;

    public SafetyAlert(AlertCategory category, AlertSeverity severity, String message,
                       List<Integer> affectedMedicineIds) {
        this(category, severity, message, affectedMedicineIds, "");
    }

    public SafetyAlert(AlertCategory category, AlertSeverity severity, String message,
                       List<Integer> affectedMedicineIds, String ruleSource) {
        this.category = Objects.requireNonNull(category, "Alert category is required.");
        this.severity = Objects.requireNonNull(severity, "Alert severity is required.");
        this.message = Objects.requireNonNull(message, "Alert message is required.");
        this.affectedMedicineIds = affectedMedicineIds == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(affectedMedicineIds));
        this.ruleSource = ruleSource == null ? "" : ruleSource.trim();
    }

    public AlertCategory getCategory() {
        return category;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public String getMessage() {
        return message;
    }

    public List<Integer> getAffectedMedicineIds() {
        return affectedMedicineIds;
    }

    public String getRuleSource() {
        return ruleSource;
    }

    @Override
    public String toString() {
        return "[" + severity + " | " + category + "] " + message;
    }
}
