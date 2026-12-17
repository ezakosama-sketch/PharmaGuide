package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.services.PrescriptionService.DraftItem;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Coordinates the doctor prescription builder and pre-save safety intelligence evaluation
 * exclusively through {@link com.pharmaguide360.services.PrescriptionService},
 * {@link com.pharmaguide360.services.MedicineService}, and
 * {@link com.pharmaguide360.services.MedicalRecordService}.
 */
public class DoctorPrescriptionsController {
    private final AppContext context;

    public DoctorPrescriptionsController(AppContext context) {
        this.context = context;
    }

    public Doctor requireCurrentDoctor() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Doctor doctor) || current.getRole() != UserRole.DOCTOR) {
            throw new UnauthorizedException("Doctor role required.");
        }
        return doctor;
    }

    public List<Patient> getAuthorizedPatients() {
        Doctor doctor = requireCurrentDoctor();
        return context.getAppointmentService().getAuthorizedPatientsForDoctor(doctor.getId()).stream()
                .filter(User::isActive)
                .toList();
    }

    public List<Allergy> getPatientAllergies(int patientId) {
        requireCurrentDoctor();
        return context.getMedicalRecordService().getAllergies(patientId);
    }

    public List<Medicine> searchCatalog(String keyword) {
        requireCurrentDoctor();
        if (keyword == null || keyword.isBlank()) {
            return context.getMedicineService().getAllMedicines();
        }
        String trimmed = keyword.trim();
        Map<Integer, Medicine> unique = new LinkedHashMap<>();
        for (Medicine m : context.getMedicineService().searchMedicineByName(trimmed)) {
            unique.put(m.getMedicineId(), m);
        }
        for (Medicine m : context.getMedicineService().searchMedicineByActiveIngredient(trimmed)) {
            unique.putIfAbsent(m.getMedicineId(), m);
        }
        for (Medicine m : context.getMedicineService().searchMedicineByDisease(trimmed)) {
            unique.putIfAbsent(m.getMedicineId(), m);
        }
        return new ArrayList<>(unique.values());
    }

    public SafetyReport evaluateDraftSafety(int patientId, List<Integer> medicineIds) {
        requireCurrentDoctor();
        return context.getPrescriptionService().evaluatePrescriptionSafety(patientId, medicineIds);
    }

    public Prescription savePrescription(int patientId, String notes, List<DraftItem> draftItems,
                                         boolean warningsAcknowledged) {
        Doctor doctor = requireCurrentDoctor();
        User target = context.getUserService().findUserById(patientId);
        if (!target.isActive()) {
            throw new ValidationException("Cannot issue a prescription for an inactive patient account.");
        }
        Prescription created = context.getPrescriptionService().createPrescriptionWithItems(
                doctor.getId(), patientId, notes, draftItems, warningsAcknowledged);
        persist();
        return created;
    }

    public List<Prescription> getIssuedPrescriptions() {
        Doctor doctor = requireCurrentDoctor();
        return context.getPrescriptionService().getDoctorPrescriptions(doctor.getId());
    }

    public String getMedicineName(int medicineId) {
        try {
            return context.getMedicineService().getMedicineDetails(medicineId).getName();
        } catch (RuntimeException ex) {
            return "#" + medicineId;
        }
    }

    public String getPatientName(int patientId) {
        try {
            return context.getUserService().findUserById(patientId).getName();
        } catch (RuntimeException ex) {
            return "#" + patientId;
        }
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
