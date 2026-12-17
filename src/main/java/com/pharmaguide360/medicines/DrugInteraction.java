package com.pharmaguide360.medicines;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.Set;

/**
 * A recorded interaction between two active ingredients. The pair is unordered.
 */
public class DrugInteraction implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Set<String> SEVERITIES = Set.of("LOW", "MODERATE", "HIGH");

    private final int interactionId;
    private final int firstIngredientId;
    private final int secondIngredientId;
    private String severity;
    private String description;
    private Boolean active = Boolean.TRUE;
    private String ruleSource = "Stored Rule: Drug Interaction Database";

    public DrugInteraction(int interactionId, int firstIngredientId, int secondIngredientId,
                           String severity, String description) {
        this(interactionId, firstIngredientId, secondIngredientId, severity, description,
                "Stored Rule: Drug Interaction Database");
    }

    public DrugInteraction(int interactionId, int firstIngredientId, int secondIngredientId,
                           String severity, String description, String ruleSource) {
        if (firstIngredientId == secondIngredientId) {
            throw new ValidationException("An interaction needs two different ingredients.");
        }
        String normalized = InputValidator.requireNonBlank("Severity", severity).toUpperCase();
        if (!SEVERITIES.contains(normalized)) {
            throw new ValidationException("Interaction severity must be LOW, MODERATE or HIGH.");
        }
        this.interactionId = interactionId;
        this.firstIngredientId = firstIngredientId;
        this.secondIngredientId = secondIngredientId;
        this.severity = normalized;
        this.description = InputValidator.requireNonBlank("Description", description);
        this.active = Boolean.TRUE;
        this.ruleSource = (ruleSource == null || ruleSource.isBlank())
                ? "Stored Rule: Drug Interaction Database"
                : ruleSource.trim();
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (active == null) {
            active = Boolean.TRUE;
        }
        if (ruleSource == null || ruleSource.isBlank()) {
            ruleSource = "Stored Rule: Drug Interaction Database";
        }
    }

    public int getInteractionId() {
        return interactionId;
    }

    public int getFirstIngredientId() {
        return firstIngredientId;
    }

    public int getSecondIngredientId() {
        return secondIngredientId;
    }

    public String getDescription() {
        return description;
    }

    public String getSeverity() {
        return severity;
    }

    public boolean isActive() {
        return active == null || active;
    }

    public String getRuleSource() {
        return ruleSource == null || ruleSource.isBlank()
                ? "Stored Rule: Drug Interaction Database"
                : ruleSource;
    }

    public void updateRule(String severity, String description, boolean active, String ruleSource) {
        String normalized = InputValidator.requireNonBlank("Severity", severity).toUpperCase();
        if (!SEVERITIES.contains(normalized)) {
            throw new ValidationException("Interaction severity must be LOW, MODERATE or HIGH.");
        }
        this.severity = normalized;
        this.description = InputValidator.requireNonBlank("Description", description);
        this.active = active;
        if (ruleSource != null && !ruleSource.isBlank()) {
            this.ruleSource = ruleSource.trim();
        }
    }

    /** True when this record describes the interaction between the two ingredients (any order). */
    public boolean checkInteraction(int ingredientA, int ingredientB) {
        return (ingredientA == firstIngredientId && ingredientB == secondIngredientId)
                || (ingredientA == secondIngredientId && ingredientB == firstIngredientId);
    }

    public String getInteractionWarning() {
        return "[" + severity + "] ingredient " + firstIngredientId + " + ingredient "
                + secondIngredientId + ": " + description;
    }

    /** Same warning, but showing ingredient names instead of ids. */
    public String getInteractionWarning(String firstName, String secondName) {
        return "[" + severity + "] " + firstName + " + " + secondName + ": " + description;
    }
}
