package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mediates Patient prescription viewing and personal in-app medication reminder management
 * through {@link com.pharmaguide360.services.PrescriptionService}.
 */
public class PatientPrescriptionsController {
    public enum StatusFilter {
        ALL, ACTIVE, EXPIRED
    }

    private final AppContext context;

    public PatientPrescriptionsController(AppContext context) {
        this.context = context;
    }

    private Patient requirePatient() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT || !current.isActive()) {
            throw new UnauthorizedException("Patient role required.");
        }
        return patient;
    }

    public List<Prescription> getMyPrescriptions(StatusFilter filter) {
        Patient patient = requirePatient();
        List<Prescription> all = context.getPrescriptionService().getPatientPrescriptions(patient.getId());
        if (filter == null || filter == StatusFilter.ALL) {
            return all;
        }
        List<Prescription> filtered = new ArrayList<>();
        for (Prescription p : all) {
            String status = context.getPrescriptionService().getPrescriptionStatus(p);
            if (filter.name().equals(status)) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    public String getPrescriptionStatus(Prescription prescription) {
        requirePatient();
        return context.getPrescriptionService().getPrescriptionStatus(prescription);
    }

    public Map<Integer, String> getMedicineNamesById() {
        requirePatient();
        Map<Integer, String> map = new HashMap<>();
        for (Medicine m : context.getMedicineService().getAllMedicines()) {
            map.put(m.getMedicineId(), m.getName());
        }
        return map;
    }

    /** Resolves doctor names safely via {@link com.pharmaguide360.services.AppointmentService#searchDoctors}. */
    public Map<Integer, String> getDoctorNamesById() {
        requirePatient();
        Map<Integer, String> map = new HashMap<>();
        for (Doctor d : context.getAppointmentService().searchDoctors("")) {
            map.put(d.getId(), d.getName());
        }
        return map;
    }

    public Map<Integer, String> getItemLabelsById() {
        Patient patient = requirePatient();
        Map<Integer, String> medNames = getMedicineNamesById();
        Map<Integer, String> labels = new HashMap<>();
        for (Prescription p : context.getPrescriptionService().getPatientPrescriptions(patient.getId())) {
            for (PrescriptionItem item : p.getItems()) {
                String medName = medNames.getOrDefault(item.getMedicineId(), "Medicine #" + item.getMedicineId());
                labels.put(item.getItemId(), "#" + item.getItemId() + " " + medName + " (" + item.getDosage() + ")");
            }
        }
        return labels;
    }

    public List<MedicationReminder> getMyReminders() {
        Patient patient = requirePatient();
        return context.getPrescriptionService().getPatientReminders(patient.getId());
    }

    public List<MedicationReminder> getDueRemindersToday() {
        Patient patient = requirePatient();
        return context.getPrescriptionService().getDueReminders(patient.getId());
    }

    public MedicationReminder createReminder(int prescriptionId, int itemId, String rawTime,
                                             LocalDate startDate, LocalDate endDate) {
        requirePatient();
        LocalTime time = InputValidator.parseTime(rawTime);
        MedicationReminder created = context.getPrescriptionService().createMedicationReminder(
                prescriptionId, itemId, time, startDate, endDate);
        persist();
        return created;
    }

    public MedicationReminder updateReminder(int reminderId, String rawTime,
                                             LocalDate startDate, LocalDate endDate) {
        requirePatient();
        LocalTime time = InputValidator.parseTime(rawTime);
        MedicationReminder updated = context.getPrescriptionService().updateMedicationReminder(
                reminderId, time, startDate, endDate);
        persist();
        return updated;
    }

    public MedicationReminder disableReminder(int reminderId) {
        requirePatient();
        MedicationReminder updated = context.getPrescriptionService().disableMedicationReminder(reminderId);
        persist();
        return updated;
    }

    public void deleteReminder(int reminderId) {
        requirePatient();
        context.getPrescriptionService().deleteMedicationReminder(reminderId);
        persist();
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException e) {
            throw new ValidationException("Failed to save data: " + e.getMessage());
        }
    }
}
