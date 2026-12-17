package com.pharmaguide360.medical;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.util.Set;

/**
 * An allergy recorded for exactly one patient.
 */
public class Allergy implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Set<String> SEVERITIES = Set.of("MILD", "MODERATE", "SEVERE");

    private final int allergyId;
    private final int patientId;
    private final String allergenName;
    private String reaction;
    private String severity;

    public Allergy(int allergyId, int patientId, String allergenName, String reaction, String severity) {
        this.allergyId = allergyId;
        this.patientId = patientId;
        this.allergenName = InputValidator.requireNonBlank("Allergen", allergenName);
        this.reaction = InputValidator.requireNonBlank("Reaction", reaction);
        this.severity = normalizeSeverity(severity);
    }

    private static String normalizeSeverity(String severity) {
        String value = InputValidator.requireNonBlank("Severity", severity).toUpperCase();
        if (!SEVERITIES.contains(value)) {
            throw new ValidationException("Severity must be MILD, MODERATE or SEVERE.");
        }
        return value;
    }

    public int getAllergyId() {
        return allergyId;
    }

    public int getPatientId() {
        return patientId;
    }

    public String getAllergenName() {
        return allergenName;
    }

    public String getReaction() {
        return reaction;
    }

    public String getSeverity() {
        return severity;
    }

    public void updateAllergy(String reaction, String severity) {
        this.reaction = InputValidator.requireNonBlank("Reaction", reaction);
        this.severity = normalizeSeverity(severity);
    }

    public String getAllergyDetails() {
        return "Allergy #" + allergyId + ": " + allergenName + " | reaction: " + reaction
                + " | severity: " + severity;
    }
}
