package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.intelligence.SafetyIntelligenceEngine;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Disease;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Medicine information service: search, ingredient matching, duplicate-ingredient detection and
 * recorded drug-interaction warnings. It only reports recorded information; it never diagnoses
 * and never claims that two medicines are clinically equivalent or safe to swap.
 */
public class MedicineService {
    private final Database db;
    private final AuthorizationGuard guard;
    private final SafetyIntelligenceEngine intelligenceEngine = new SafetyIntelligenceEngine();
    private final AuditService audit;

    public MedicineService(Database db) {
        this.db = db;
        this.guard = AuthorizationGuard.unenforced(db);
        this.audit = new AuditService(db);
    }

    public MedicineService(Database db, SessionContext session) {
        this.db = db;
        this.guard = AuthorizationGuard.enforced(db, session);
        this.audit = new AuditService(db, session);
    }

    public List<Medicine> getAllMedicines() {
        guard.requireAuthenticated();
        return new ArrayList<>(db.getMedicines().values());
    }

    public Medicine getMedicineDetails(int medicineId) {
        guard.requireAuthenticated();
        Medicine medicine = db.getMedicines().get(medicineId);
        if (medicine == null) {
            throw new MedicineNotFoundException(medicineId);
        }
        return medicine;
    }

    /** Case-insensitive "contains" search on the medicine name or one of its ingredient names. */
    public List<Medicine> searchMedicineByName(String keyword) {
        guard.requireAuthenticated();
        String needle = InputValidator.requireNonBlank("Search text", keyword).toLowerCase();
        List<Medicine> result = new ArrayList<>();
        for (Medicine m : db.getMedicines().values()) {
            boolean nameMatch = m.getName().toLowerCase().contains(needle);
            boolean ingredientMatch = m.getActiveIngredients().stream()
                    .anyMatch(i -> i.getName().toLowerCase().contains(needle));
            if (nameMatch || ingredientMatch) {
                result.add(m);
            }
        }
        return result;
    }

    /**
     * Case-insensitive exact search by complete active ingredient name (trimmed).
     * Avoids false matches from unrelated partial strings while supporting medicines
     * that contain multiple active ingredients.
     */
    public List<Medicine> searchMedicineByActiveIngredient(String ingredientName) {
        guard.requireAuthenticated();
        String needle = InputValidator.requireNonBlank("Active ingredient", ingredientName).toLowerCase();
        List<Medicine> result = new ArrayList<>();
        for (Medicine m : db.getMedicines().values()) {
            boolean match = m.getActiveIngredients().stream()
                    .anyMatch(i -> i.getName().trim().toLowerCase().equals(needle));
            if (match) {
                result.add(m);
            }
        }
        return result;
    }

    public List<Medicine> searchMedicineByDisease(String diseaseName) {
        guard.requireAuthenticated();
        InputValidator.requireNonBlank("Disease", diseaseName);
        List<Medicine> result = new ArrayList<>();
        for (Medicine m : db.getMedicines().values()) {
            if (m.isRelatedToDisease(diseaseName)) {
                result.add(m);
            }
        }
        return result;
    }

    /**
     * Medicines that share at least one active ingredient with the given medicine.
     * This is an information list only and does NOT prove that they are interchangeable.
     */
    public List<Medicine> findAlternativesByIngredient(int medicineId) {
        guard.requireAuthenticated();
        Medicine source = getMedicineDetails(medicineId);
        List<Medicine> result = new ArrayList<>();
        for (Medicine other : db.getMedicines().values()) {
            if (other.getMedicineId() == medicineId) {
                continue;
            }
            if (!findSharedIngredients(source, other).isEmpty()) {
                result.add(other);
            }
        }
        return result;
    }

    /** Returns the active ingredients shared between two medicines. */
    public List<ActiveIngredient> findSharedIngredients(int sourceMedicineId, int otherMedicineId) {
        guard.requireAuthenticated();
        Medicine source = getMedicineDetails(sourceMedicineId);
        Medicine other = getMedicineDetails(otherMedicineId);
        return findSharedIngredients(source, other);
    }

    private static List<ActiveIngredient> findSharedIngredients(Medicine source, Medicine other) {
        List<ActiveIngredient> shared = new ArrayList<>();
        for (ActiveIngredient ingredient : source.getActiveIngredients()) {
            if (other.hasIngredient(ingredient.getIngredientId())
                    || other.hasIngredient(ingredient.getName())) {
                shared.add(ingredient);
            }
        }
        return shared;
    }

    /**
     * Finds active ingredients that appear in more than one of the selected medicines.
     *
     * @return ingredient mapped to the medicines containing it (only ingredients found in 2+ entries)
     */
    public Map<ActiveIngredient, List<Medicine>> checkDuplicateIngredients(List<Integer> medicineIds) {
        guard.requireAuthenticated();
        Map<ActiveIngredient, List<Medicine>> byIngredient = new LinkedHashMap<>();
        for (Integer id : medicineIds) {
            Medicine medicine = getMedicineDetails(id);
            for (ActiveIngredient ingredient : medicine.getActiveIngredients()) {
                byIngredient.computeIfAbsent(ingredient, k -> new ArrayList<>()).add(medicine);
            }
        }
        byIngredient.values().removeIf(list -> list.size() < 2);
        return byIngredient;
    }

    /** Recorded interactions between any two ingredients contained in the selected medicines. */
    public List<DrugInteraction> checkDrugInteractions(List<Integer> medicineIds) {
        guard.requireAuthenticated();
        Set<Integer> ingredientIds = new LinkedHashSet<>();
        for (Integer id : medicineIds) {
            for (ActiveIngredient ingredient : getMedicineDetails(id).getActiveIngredients()) {
                ingredientIds.add(ingredient.getIngredientId());
            }
        }
        List<DrugInteraction> found = new ArrayList<>();
        for (DrugInteraction interaction : db.getInteractions().values()) {
            if (ingredientIds.contains(interaction.getFirstIngredientId())
                    && ingredientIds.contains(interaction.getSecondIngredientId())) {
                found.add(interaction);
            }
        }
        return found;
    }

    /** Warning text of an interaction using ingredient names. */
    public String describeInteraction(DrugInteraction interaction) {
        guard.requireAuthenticated();
        ActiveIngredient a = db.getIngredients().get(interaction.getFirstIngredientId());
        ActiveIngredient b = db.getIngredients().get(interaction.getSecondIngredientId());
        String first = a == null ? "ingredient " + interaction.getFirstIngredientId() : a.getName();
        String second = b == null ? "ingredient " + interaction.getSecondIngredientId() : b.getName();
        return interaction.getInteractionWarning(first, second);
    }

    /** Evaluates duplicate ingredients and recorded drug interactions across multiple medicines. */
    public SafetyReport analyzeMedicineSafety(List<Integer> medicineIds) {
        guard.requireAuthenticated();
        return intelligenceEngine.evaluate(db, null, medicineIds);
    }

    public List<ActiveIngredient> getAllIngredients() {
        guard.requireAuthenticated();
        return new ArrayList<>(db.getIngredients().values());
    }

    // ---- catalogue maintenance (administrator) ----

    private ActiveIngredient findOrCreateIngredient(String name) {
        String clean = InputValidator.requireNonBlank("Ingredient name", name);
        for (ActiveIngredient i : db.getIngredients().values()) {
            if (i.getName().equalsIgnoreCase(clean)) {
                return i;
            }
        }
        ActiveIngredient created = new ActiveIngredient(db.getIdGenerator().nextId("ingredient"), clean, "");
        db.getIngredients().put(created.getIngredientId(), created);
        return created;
    }

    private Disease findOrCreateDisease(String name) {
        String clean = InputValidator.requireNonBlank("Disease name", name);
        for (Disease d : db.getDiseases().values()) {
            if (d.getName().equalsIgnoreCase(clean)) {
                return d;
            }
        }
        Disease created = new Disease(db.getIdGenerator().nextId("disease"), clean, "");
        db.getDiseases().put(created.getDiseaseId(), created);
        return created;
    }

    /** Adds a medicine; missing ingredients and diseases are created automatically. */
    public Medicine addMedicine(String name, String description, String dosageInformation,
                                List<String> ingredientNames, List<String> diseaseNames,
                                List<String> sideEffects, List<String> warnings) {
        guard.requireRole(UserRole.ADMIN);
        String cleanName = InputValidator.requireNonBlank("Medicine name", name);
        boolean exists = db.getMedicines().values().stream().anyMatch(m -> m.getName().equalsIgnoreCase(cleanName));
        if (exists) {
            throw new ValidationException("A medicine named " + cleanName + " already exists.");
        }
        if (ingredientNames == null || ingredientNames.isEmpty()) {
            throw new ValidationException("At least one active ingredient is required.");
        }
        Medicine medicine = new Medicine(db.getIdGenerator().nextId("medicine"), cleanName, description,
                dosageInformation);
        for (String n : ingredientNames) {
            medicine.addActiveIngredient(findOrCreateIngredient(n));
        }
        if (diseaseNames != null) {
            for (String n : diseaseNames) {
                medicine.addRelatedDisease(findOrCreateDisease(n));
            }
        }
        if (sideEffects != null) {
            sideEffects.forEach(medicine::addSideEffect);
        }
        if (warnings != null) {
            warnings.forEach(medicine::addWarning);
        }
        db.getMedicines().put(medicine.getMedicineId(), medicine);
        audit.record("MEDICINE_CREATE", "Medicine", medicine.getMedicineId(),
                "Added medicine " + medicine.getName(), true);
        return medicine;
    }

    /** Updates an existing medicine and its ingredients/diseases/warnings (administrator operation). */
    public Medicine updateMedicine(int medicineId, String name, String description, String dosageInformation,
                                   List<String> ingredientNames, List<String> diseaseNames,
                                   List<String> sideEffects, List<String> warnings) {
        guard.requireRole(UserRole.ADMIN);
        Medicine medicine = getMedicineDetails(medicineId);
        String cleanName = InputValidator.requireNonBlank("Medicine name", name);
        boolean duplicateName = db.getMedicines().values().stream()
                .anyMatch(m -> m.getMedicineId() != medicineId && m.getName().equalsIgnoreCase(cleanName));
        if (duplicateName) {
            throw new ValidationException("A medicine named " + cleanName + " already exists.");
        }
        if (ingredientNames == null || ingredientNames.isEmpty()) {
            throw new ValidationException("At least one active ingredient is required.");
        }
        List<ActiveIngredient> resolvedIngredients = new ArrayList<>();
        for (String n : ingredientNames) {
            resolvedIngredients.add(findOrCreateIngredient(n));
        }
        List<Disease> resolvedDiseases = new ArrayList<>();
        if (diseaseNames != null) {
            for (String n : diseaseNames) {
                resolvedDiseases.add(findOrCreateDisease(n));
            }
        }
        medicine.updateDetails(cleanName, description, dosageInformation);
        medicine.replaceActiveIngredients(resolvedIngredients);
        medicine.replaceRelatedDiseases(resolvedDiseases);
        medicine.replaceSideEffects(sideEffects);
        medicine.replaceWarnings(warnings);
        audit.record("MEDICINE_UPDATE", "Medicine", medicineId,
                "Updated medicine " + medicine.getName(), true);
        return medicine;
    }

    public List<DrugInteraction> getAllDrugInteractions() {
        guard.requireAuthenticated();
        return new ArrayList<>(db.getInteractions().values());
    }

    public DrugInteraction addDrugInteraction(int firstIngredientId, int secondIngredientId, String severity,
                                              String description) {
        return addDrugInteraction(firstIngredientId, secondIngredientId, severity, description,
                "Stored Rule: Drug Interaction Database");
    }

    public DrugInteraction addDrugInteraction(int firstIngredientId, int secondIngredientId, String severity,
                                              String description, String ruleSource) {
        guard.requireRole(UserRole.ADMIN);
        if (!db.getIngredients().containsKey(firstIngredientId)
                || !db.getIngredients().containsKey(secondIngredientId)) {
            throw new ValidationException("Both ingredient ids must exist.");
        }
        boolean duplicate = db.getInteractions().values().stream()
                .anyMatch(x -> x.checkInteraction(firstIngredientId, secondIngredientId));
        if (duplicate) {
            throw new ValidationException("A drug interaction between these two ingredients is already recorded.");
        }
        DrugInteraction interaction = new DrugInteraction(db.getIdGenerator().nextId("interaction"),
                firstIngredientId, secondIngredientId, severity, description, ruleSource);
        db.getInteractions().put(interaction.getInteractionId(), interaction);
        audit.record("INTERACTION_CREATE", "DrugInteraction", interaction.getInteractionId(),
                "Added interaction rule #" + interaction.getInteractionId() + " (" + interaction.getSeverity() + ")", true);
        return interaction;
    }

    public DrugInteraction updateDrugInteraction(int interactionId, String severity,
                                                 String description, boolean active, String ruleSource) {
        guard.requireRole(UserRole.ADMIN);
        DrugInteraction interaction = db.getInteractions().get(interactionId);
        if (interaction == null) {
            throw new ValidationException("Drug interaction rule not found with id: " + interactionId);
        }
        interaction.updateRule(severity, description, active, ruleSource);
        audit.record("INTERACTION_UPDATE", "DrugInteraction", interactionId,
                "Updated interaction #" + interactionId + " active=" + active + " severity=" + interaction.getSeverity(),
                true);
        return interaction;
    }

    /** Removes a rule only when it is not actively referenced alongside saved prescriptions. */
    public void removeDrugInteraction(int interactionId) {
        guard.requireRole(UserRole.ADMIN);
        DrugInteraction interaction = db.getInteractions().get(interactionId);
        if (interaction == null) {
            throw new ValidationException("Drug interaction rule not found with id: " + interactionId);
        }
        if (interaction.isActive()) {
            throw new ValidationException("Deactivate this safety rule before removing it to preserve safety history.");
        }
        db.getInteractions().remove(interactionId);
        audit.record("INTERACTION_REMOVE", "DrugInteraction", interactionId,
                "Removed inactive interaction rule #" + interactionId, true);
    }
}
