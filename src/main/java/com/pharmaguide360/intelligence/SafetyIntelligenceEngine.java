package com.pharmaguide360.intelligence;

import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.storage.Database;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure-Java rule-based safety intelligence engine. Evaluates duplicate active ingredients,
 * recorded pairwise drug interactions, and recorded patient allergies across a medicine set.
 * All outputs are educational demo checks and never medically validated clinical advice.
 */
public class SafetyIntelligenceEngine {

    /** Evaluates duplicate ingredients, recorded interactions, and (if patientId != null) allergies. */
    public SafetyReport evaluate(Database db, Integer patientId, List<Integer> medicineIds) {
        if (db == null) {
            throw new IllegalArgumentException("Database is required.");
        }
        if (medicineIds == null || medicineIds.isEmpty()) {
            return new SafetyReport(List.of());
        }
        List<Medicine> resolved = new ArrayList<>(medicineIds.size());
        for (Integer id : medicineIds) {
            if (id == null) {
                throw new MedicineNotFoundException("Medicine id must not be null.");
            }
            Medicine medicine = db.getMedicines().get(id);
            if (medicine == null) {
                throw new MedicineNotFoundException(id);
            }
            resolved.add(medicine);
        }

        List<SafetyAlert> alerts = new ArrayList<>();
        collectDuplicateIngredientAlerts(resolved, alerts);
        collectDrugInteractionAlerts(db, resolved, alerts);
        if (patientId != null) {
            collectAllergyAlerts(db, patientId, resolved, alerts);
        }
        return new SafetyReport(alerts);
    }

    private void collectDuplicateIngredientAlerts(List<Medicine> medicines, List<SafetyAlert> alerts) {
        Map<Integer, Medicine> uniqueMedicines = new LinkedHashMap<>();
        for (Medicine medicine : medicines) {
            uniqueMedicines.put(medicine.getMedicineId(), medicine);
        }
        if (uniqueMedicines.size() < 2) {
            return;
        }
        Map<ActiveIngredient, List<Medicine>> byIngredient = new LinkedHashMap<>();
        for (Medicine medicine : uniqueMedicines.values()) {
            Set<ActiveIngredient> uniqueInMedicine = new LinkedHashSet<>(medicine.getActiveIngredients());
            for (ActiveIngredient ingredient : uniqueInMedicine) {
                byIngredient.computeIfAbsent(ingredient, k -> new ArrayList<>()).add(medicine);
            }
        }
        for (Map.Entry<ActiveIngredient, List<Medicine>> entry : byIngredient.entrySet()) {
            if (entry.getValue().size() >= 2) {
                Set<Integer> affectedIds = new LinkedHashSet<>();
                List<String> names = new ArrayList<>();
                for (Medicine m : entry.getValue()) {
                    affectedIds.add(m.getMedicineId());
                    names.add(m.getName());
                }
                alerts.add(new SafetyAlert(
                        AlertCategory.DUPLICATE_INGREDIENT,
                        AlertSeverity.MODERATE,
                        "Duplicate active ingredient '" + entry.getKey().getName()
                                + "' appears across selected medicines: " + String.join(", ", names) + ".",
                        new ArrayList<>(affectedIds),
                        "Stored Rule: Duplicate Active Ingredient Check — Ingredient #"
                                + entry.getKey().getIngredientId() + " (" + entry.getKey().getName()
                                + ") is shared across " + entry.getValue().size() + " distinct selected medicines."));
            }
        }
    }

    private void collectDrugInteractionAlerts(Database db, List<Medicine> medicines, List<SafetyAlert> alerts) {
        Map<Integer, Medicine> uniqueMedicines = new LinkedHashMap<>();
        for (Medicine m : medicines) {
            uniqueMedicines.put(m.getMedicineId(), m);
        }
        List<Medicine> distinctList = new ArrayList<>(uniqueMedicines.values());
        Set<Integer> reportedInteractionIds = new LinkedHashSet<>();

        for (DrugInteraction interaction : db.getInteractions().values()) {
            if (!interaction.isActive() || reportedInteractionIds.contains(interaction.getInteractionId())) {
                continue;
            }
            Set<Integer> affectedMedicineIds = new LinkedHashSet<>();
            boolean hasFirst = false;
            boolean hasSecond = false;
            for (Medicine m : distinctList) {
                boolean containsFirst = m.hasIngredient(interaction.getFirstIngredientId());
                boolean containsSecond = m.hasIngredient(interaction.getSecondIngredientId());
                if (containsFirst) {
                    hasFirst = true;
                    affectedMedicineIds.add(m.getMedicineId());
                }
                if (containsSecond) {
                    hasSecond = true;
                    affectedMedicineIds.add(m.getMedicineId());
                }
            }
            if (hasFirst && hasSecond) {
                reportedInteractionIds.add(interaction.getInteractionId());
                ActiveIngredient a = db.getIngredients().get(interaction.getFirstIngredientId());
                ActiveIngredient b = db.getIngredients().get(interaction.getSecondIngredientId());
                String firstName = a == null ? "ingredient " + interaction.getFirstIngredientId() : a.getName();
                String secondName = b == null ? "ingredient " + interaction.getSecondIngredientId() : b.getName();
                alerts.add(new SafetyAlert(
                        AlertCategory.DRUG_INTERACTION,
                        mapInteractionSeverity(interaction.getSeverity()),
                        interaction.getInteractionWarning(firstName, secondName),
                        new ArrayList<>(affectedMedicineIds),
                        interaction.getRuleSource() + " — DrugInteraction #"
                                + interaction.getInteractionId() + " (" + interaction.getSeverity()
                                + ") between " + firstName + " (#" + interaction.getFirstIngredientId()
                                + ") and " + secondName + " (#" + interaction.getSecondIngredientId() + ")."));
            }
        }
    }

    private void collectAllergyAlerts(Database db, int patientId, List<Medicine> medicines, List<SafetyAlert> alerts) {
        MedicalHistory history = db.getMedicalHistories().get(patientId);
        if (history == null || history.getAllergies().isEmpty()) {
            return;
        }
        Set<Integer> seenMedicineIds = new LinkedHashSet<>();
        List<Medicine> distinctMedicines = new ArrayList<>();
        for (Medicine m : medicines) {
            if (seenMedicineIds.add(m.getMedicineId())) {
                distinctMedicines.add(m);
            }
        }
        for (Allergy allergy : history.getAllergies()) {
            String allergen = allergy.getAllergenName().trim();
            for (Medicine medicine : distinctMedicines) {
                String matchReason = findAllergyMatchReason(allergen, medicine);
                if (matchReason != null) {
                    String msg = "ALLERGY WARNING: patient has a recorded " + allergy.getSeverity()
                            + " allergy to " + allergy.getAllergenName() + " (reaction: " + allergy.getReaction()
                            + "). " + medicine.getName() + " matches through " + matchReason
                            + ". Please review before prescribing.";
                    alerts.add(new SafetyAlert(
                            AlertCategory.ALLERGY_MATCH,
                            mapAllergySeverity(allergy.getSeverity()),
                            msg,
                            List.of(medicine.getMedicineId()),
                            "Stored Rule: Allergy #" + allergy.getAllergyId()
                                    + " (" + allergy.getAllergenName() + ", " + allergy.getSeverity()
                                    + ") matched via " + matchReason + "."));
                }
            }
        }
    }

    /**
     * Checks exact medicine/ingredient names and word-bounded token matches in ingredient names
     * and descriptions, preventing unsafe arbitrary substring false positives (e.g. "in" matching "pain").
     */
    static String findAllergyMatchReason(String allergenRaw, Medicine medicine) {
        if (allergenRaw == null || allergenRaw.isBlank()) {
            return null;
        }
        String allergen = allergenRaw.trim();
        if (medicine.getName().equalsIgnoreCase(allergen)) {
            return "the medicine name";
        }
        for (ActiveIngredient ingredient : medicine.getActiveIngredients()) {
            if (ingredient.getName().equalsIgnoreCase(allergen)) {
                return "the active ingredient " + ingredient.getName();
            }
        }
        for (ActiveIngredient ingredient : medicine.getActiveIngredients()) {
            if (containsWholeWordOrPhrase(ingredient.getName(), allergen)) {
                return "the active ingredient " + ingredient.getName();
            }
            if (containsWholeWordOrPhrase(ingredient.getDescription(), allergen)) {
                return "the active ingredient " + ingredient.getName()
                        + " (" + ingredient.getDescription() + ")";
            }
        }
        return null;
    }

    /**
     * Performs a case-insensitive whole-word/phrase boundary check (never matching inside another word).
     * Requires at least 3 characters for token matching to avoid noisy 1-2 character fragments.
     */
    static boolean containsWholeWordOrPhrase(String text, String term) {
        if (text == null || text.isBlank() || term == null) {
            return false;
        }
        String cleanTerm = term.trim();
        if (cleanTerm.length() < 3) {
            return false;
        }
        Pattern pattern = Pattern.compile(
                "(?i)(?<![\\p{Alnum}])" + Pattern.quote(cleanTerm) + "(?![\\p{Alnum}])");
        return pattern.matcher(text).find();
    }

    private static AlertSeverity mapInteractionSeverity(String severity) {
        return switch (severity.toUpperCase()) {
            case "HIGH" -> AlertSeverity.HIGH;
            case "MODERATE" -> AlertSeverity.MODERATE;
            default -> AlertSeverity.LOW;
        };
    }

    private static AlertSeverity mapAllergySeverity(String severity) {
        return switch (severity.toUpperCase()) {
            case "SEVERE" -> AlertSeverity.HIGH;
            case "MODERATE" -> AlertSeverity.MODERATE;
            default -> AlertSeverity.LOW;
        };
    }
}
