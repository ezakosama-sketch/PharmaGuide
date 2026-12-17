package com.pharmaguide360.prescriptions;

import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;

/**
 * One medicine line of a prescription. The extra itemId lets reminders point to a single line.
 */
public class PrescriptionItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int itemId;
    private final int medicineId;
    private String dosage;
    private String frequency;
    private int durationDays;
    private String instructions;

    public PrescriptionItem(int itemId, int medicineId, String dosage, String frequency,
                            int durationDays, String instructions) {
        this.itemId = itemId;
        this.medicineId = InputValidator.requirePositive("Medicine id", medicineId);
        this.dosage = InputValidator.requireNonBlank("Dosage", dosage);
        this.frequency = InputValidator.requireNonBlank("Frequency", frequency);
        this.durationDays = InputValidator.requirePositive("Duration (days)", durationDays);
        this.instructions = instructions == null ? "" : instructions.trim();
    }

    public int getItemId() {
        return itemId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public String getDosage() {
        return dosage;
    }

    public String getFrequency() {
        return frequency;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public String getInstructions() {
        return instructions;
    }

    public void updateDosage(String dosage) {
        this.dosage = InputValidator.requireNonBlank("Dosage", dosage);
    }

    public void updateInstructions(String instructions) {
        this.instructions = instructions == null ? "" : instructions.trim();
    }

    public void updateDetails(String dosage, String frequency, int durationDays, String instructions) {
        this.dosage = InputValidator.requireNonBlank("Dosage", dosage);
        this.frequency = InputValidator.requireNonBlank("Frequency", frequency);
        this.durationDays = InputValidator.requirePositive("Duration (days)", durationDays);
        this.instructions = instructions == null ? "" : instructions.trim();
    }

    public String getItemDetails() {
        return "Item #" + itemId + ": medicine " + medicineId + " | " + dosage + " | " + frequency
                + " | " + durationDays + " days" + (instructions.isEmpty() ? "" : " | " + instructions);
    }
}
