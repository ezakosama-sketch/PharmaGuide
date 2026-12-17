package com.pharmaguide360.medicines;

import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A medicine of the catalogue. Ingredients and diseases are shared objects (aggregation):
 * the same {@link ActiveIngredient} can belong to many medicines.
 * All catalogue data in this project is SAMPLE EDUCATIONAL DATA, not medical advice.
 */
public class Medicine implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int medicineId;
    private String name;
    private String description;
    private String dosageInformation;
    private final List<ActiveIngredient> activeIngredients = new ArrayList<>();
    private final List<Disease> relatedDiseases = new ArrayList<>();
    private final List<String> sideEffects = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    public Medicine(int medicineId, String name, String description, String dosageInformation) {
        this.medicineId = medicineId;
        this.name = InputValidator.requireNonBlank("Medicine name", name);
        this.description = description == null ? "" : description.trim();
        this.dosageInformation = dosageInformation == null ? "" : dosageInformation.trim();
    }

    public int getMedicineId() {
        return medicineId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getDosageInformation() {
        return dosageInformation;
    }

    public void updateDetails(String name, String description, String dosageInformation) {
        this.name = InputValidator.requireNonBlank("Medicine name", name);
        this.description = description == null ? "" : description.trim();
        this.dosageInformation = dosageInformation == null ? "" : dosageInformation.trim();
    }

    public void replaceActiveIngredients(List<ActiveIngredient> ingredients) {
        if (ingredients == null || ingredients.isEmpty()) {
            throw new com.pharmaguide360.exceptions.ValidationException("At least one active ingredient is required.");
        }
        activeIngredients.clear();
        ingredients.forEach(this::addActiveIngredient);
    }

    public void replaceRelatedDiseases(List<Disease> diseases) {
        relatedDiseases.clear();
        if (diseases != null) {
            diseases.forEach(this::addRelatedDisease);
        }
    }

    public void replaceSideEffects(List<String> effects) {
        sideEffects.clear();
        if (effects != null) {
            effects.forEach(this::addSideEffect);
        }
    }

    public void replaceWarnings(List<String> newWarnings) {
        warnings.clear();
        if (newWarnings != null) {
            newWarnings.forEach(this::addWarning);
        }
    }

    public void addActiveIngredient(ActiveIngredient ingredient) {
        if (ingredient != null && !activeIngredients.contains(ingredient)) {
            activeIngredients.add(ingredient);
        }
    }

    /** Links the disease to this medicine (and the medicine id to the disease). */
    public void addRelatedDisease(Disease disease) {
        if (disease != null && !relatedDiseases.contains(disease)) {
            relatedDiseases.add(disease);
            disease.addRelatedMedicine(medicineId);
        }
    }

    public void addSideEffect(String sideEffect) {
        sideEffects.add(InputValidator.requireNonBlank("Side effect", sideEffect));
    }

    public void addWarning(String warning) {
        warnings.add(InputValidator.requireNonBlank("Warning", warning));
    }

    public List<ActiveIngredient> getActiveIngredients() {
        return Collections.unmodifiableList(activeIngredients);
    }

    public List<Disease> getRelatedDiseases() {
        return Collections.unmodifiableList(relatedDiseases);
    }

    public List<String> getSideEffects() {
        return Collections.unmodifiableList(sideEffects);
    }

    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    /** True when a related disease name contains the given text (case-insensitive). */
    public boolean isRelatedToDisease(String diseaseName) {
        if (diseaseName == null || diseaseName.isBlank()) {
            return false;
        }
        String needle = diseaseName.trim().toLowerCase();
        return relatedDiseases.stream().anyMatch(d -> d.getName().toLowerCase().contains(needle));
    }

    public boolean hasIngredient(int ingredientId) {
        return activeIngredients.stream().anyMatch(i -> i.getIngredientId() == ingredientId);
    }

    public boolean hasIngredient(String ingredientName) {
        return ingredientName != null && activeIngredients.stream()
                .anyMatch(i -> i.getName().equalsIgnoreCase(ingredientName.trim()));
    }

    public String getMedicineInfo() {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder();
        sb.append("Medicine #").append(medicineId).append(": ").append(name).append(nl);
        sb.append("Description: ").append(description).append(nl);
        sb.append("Active ingredients: ").append(activeIngredients.isEmpty() ? "none" : activeIngredients).append(nl);
        sb.append("Related to: ").append(relatedDiseases.isEmpty() ? "none" : relatedDiseases).append(nl);
        sb.append("Dosage information: ").append(dosageInformation).append(nl);
        sb.append("Side effects: ").append(sideEffects.isEmpty() ? "none listed" : String.join("; ", sideEffects)).append(nl);
        sb.append("Warnings: ").append(warnings.isEmpty() ? "none listed" : String.join("; ", warnings));
        return sb.toString();
    }

    @Override
    public String toString() {
        return name;
    }
}
