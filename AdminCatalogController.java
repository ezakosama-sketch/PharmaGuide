package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Coordinates administrator medicine catalog and drug-interaction safety rule management
 * strictly through {@link com.pharmaguide360.services.MedicineService}.
 */
public class AdminCatalogController {
    private final AppContext context;

    public AdminCatalogController(AppContext context) {
        this.context = context;
    }

    public Admin requireCurrentAdmin() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Admin admin) || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        return admin;
    }

    public List<Medicine> searchMedicines(String keyword) {
        requireCurrentAdmin();
        if (keyword == null || keyword.isBlank()) {
            return context.getMedicineService().getAllMedicines();
        }
        String q = keyword.trim();
        Map<Integer, Medicine> unique = new LinkedHashMap<>();
        for (Medicine m : context.getMedicineService().searchMedicineByName(q)) {
            unique.put(m.getMedicineId(), m);
        }
        for (Medicine m : context.getMedicineService().searchMedicineByActiveIngredient(q)) {
            unique.putIfAbsent(m.getMedicineId(), m);
        }
        for (Medicine m : context.getMedicineService().searchMedicineByDisease(q)) {
            unique.putIfAbsent(m.getMedicineId(), m);
        }
        return new ArrayList<>(unique.values());
    }

    public Medicine addMedicine(String name, String description, String dosageInfo,
                                String ingredientsCsv, String diseasesCsv,
                                String sideEffectsCsv, String warningsCsv) {
        requireCurrentAdmin();
        Medicine created = context.getMedicineService().addMedicine(
                name, description, dosageInfo,
                splitCsv(ingredientsCsv), splitCsv(diseasesCsv),
                splitCsv(sideEffectsCsv), splitCsv(warningsCsv));
        persist();
        return created;
    }

    public Medicine updateMedicine(int medicineId, String name, String description, String dosageInfo,
                                   String ingredientsCsv, String diseasesCsv,
                                   String sideEffectsCsv, String warningsCsv) {
        requireCurrentAdmin();
        Medicine updated = context.getMedicineService().updateMedicine(
                medicineId, name, description, dosageInfo,
                splitCsv(ingredientsCsv), splitCsv(diseasesCsv),
                splitCsv(sideEffectsCsv), splitCsv(warningsCsv));
        persist();
        return updated;
    }

    public List<ActiveIngredient> getAllIngredients() {
        requireCurrentAdmin();
        return context.getMedicineService().getAllIngredients();
    }

    public List<DrugInteraction> searchInteractions(String keyword) {
        requireCurrentAdmin();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return context.getMedicineService().getAllDrugInteractions().stream()
                .filter(rule -> {
                    if (needle.isEmpty()) {
                        return true;
                    }
                    String first = resolveIngredientName(rule.getFirstIngredientId()).toLowerCase();
                    String second = resolveIngredientName(rule.getSecondIngredientId()).toLowerCase();
                    return first.contains(needle)
                            || second.contains(needle)
                            || rule.getSeverity().toLowerCase().contains(needle)
                            || rule.getDescription().toLowerCase().contains(needle)
                            || rule.getRuleSource().toLowerCase().contains(needle);
                })
                .toList();
    }

    public DrugInteraction addInteraction(int firstIngredientId, int secondIngredientId,
                                          String severity, String description, String ruleSource) {
        requireCurrentAdmin();
        DrugInteraction created = context.getMedicineService().addDrugInteraction(
                firstIngredientId, secondIngredientId, severity, description, ruleSource);
        persist();
        return created;
    }

    public DrugInteraction updateInteraction(int interactionId, String severity,
                                             String description, boolean active, String ruleSource) {
        requireCurrentAdmin();
        DrugInteraction updated = context.getMedicineService().updateDrugInteraction(
                interactionId, severity, description, active, ruleSource);
        persist();
        return updated;
    }

    public void removeInteraction(int interactionId) {
        requireCurrentAdmin();
        context.getMedicineService().removeDrugInteraction(interactionId);
        persist();
    }

    public String resolveIngredientName(int ingredientId) {
        for (ActiveIngredient ing : context.getMedicineService().getAllIngredients()) {
            if (ing.getIngredientId() == ingredientId) {
                return ing.getName();
            }
        }
        return "#" + ingredientId;
    }

    private List<String> splitCsv(String text) {
        List<String> list = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return list;
        }
        for (String part : text.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return list;
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
