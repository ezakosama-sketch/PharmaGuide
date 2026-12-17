package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Mediates Patient medicine catalog exploration, alternative lookup, and rule-based
 * safety analysis via {@link com.pharmaguide360.services.MedicineService} and
 * {@link com.pharmaguide360.services.PrescriptionService}.
 */
public class PatientMedicinesController {
    public enum SearchMode {
        BY_NAME,
        BY_INGREDIENT,
        BY_DISEASE
    }

    private final AppContext context;

    public PatientMedicinesController(AppContext context) {
        this.context = context;
    }

    private Patient requirePatient() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT || !current.isActive()) {
            throw new UnauthorizedException("Patient role required.");
        }
        return patient;
    }

    public List<Medicine> getAllMedicines() {
        requirePatient();
        return context.getMedicineService().getAllMedicines();
    }

    public List<Medicine> searchMedicines(SearchMode mode, String keyword) {
        requirePatient();
        if (keyword == null || keyword.isBlank()) {
            return context.getMedicineService().getAllMedicines();
        }
        return switch (mode == null ? SearchMode.BY_NAME : mode) {
            case BY_NAME -> context.getMedicineService().searchMedicineByName(keyword);
            case BY_INGREDIENT -> context.getMedicineService().searchMedicineByActiveIngredient(keyword);
            case BY_DISEASE -> context.getMedicineService().searchMedicineByDisease(keyword);
        };
    }

    public Medicine getMedicineDetails(int medicineId) {
        requirePatient();
        return context.getMedicineService().getMedicineDetails(medicineId);
    }

    public List<Medicine> findAlternatives(int medicineId) {
        requirePatient();
        return context.getMedicineService().findAlternativesByIngredient(medicineId);
    }

    public List<ActiveIngredient> findSharedIngredients(int sourceMedicineId, int alternativeMedicineId) {
        requirePatient();
        return context.getMedicineService().findSharedIngredients(sourceMedicineId, alternativeMedicineId);
    }

    public record PharmacyMedicineOffer(
            int pharmacyId,
            String pharmacyName,
            String pharmacyAddress,
            BigDecimal price,
            int quantity) {
    }

    /**
     * Lists active pharmacy inventory offers for a given medicine so catalog cards and
     * detail panels display real stored prices and stock counts.
     */
    public List<PharmacyMedicineOffer> getActivePharmacyOffers(int medicineId) {
        requirePatient();
        List<Pharmacy> pharmacies = context.getPharmacyService().findPharmaciesWithMedicine(medicineId);
        List<PharmacyMedicineOffer> offers = new ArrayList<>();
        for (Pharmacy pharmacy : pharmacies) {
            if (!pharmacy.isActive()) {
                continue;
            }
            for (InventoryItem item : pharmacy.getInventory()) {
                if (item.getMedicineId() == medicineId && item.getQuantity() > 0) {
                    offers.add(new PharmacyMedicineOffer(
                            pharmacy.getPharmacyId(),
                            pharmacy.getName(),
                            pharmacy.getAddress(),
                            item.getPrice(),
                            item.getQuantity()));
                }
            }
        }
        return offers;
    }

    /**
     * Evaluates duplicate active ingredients, recorded drug interactions, and the logged-in
     * patient's recorded allergies across the selected medicines using stored catalog rules only.
     */
    public SafetyReport analyzeSafetyForPatient(List<Integer> medicineIds) {
        Patient patient = requirePatient();
        if (medicineIds == null || medicineIds.isEmpty()) {
            throw new ValidationException(context.tr("med.selectAtLeastOne"));
        }
        return context.getPrescriptionService().evaluatePrescriptionSafety(patient.getId(), medicineIds);
    }
}
